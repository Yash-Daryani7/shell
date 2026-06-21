import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Scanner;

public class Main {

    static String currentDirectory;
    static ArrayList<Job> backgroundJobs = new ArrayList<>();

    static class Job {
        int id;
        Process process;
        String command;

        public Job(int id, Process process, String command) {
            this.id = id;
            this.process = process;
            this.command = command;
        }
    }

    static boolean isBuiltin(String cmd) {
        return cmd.equals("exit") || cmd.equals("echo") || cmd.equals("pwd") || 
               cmd.equals("cd") || cmd.equals("type") || cmd.equals("jobs");
    }

    static void executeBuiltin(ArrayList<String> tokens, PrintStream outStream, PrintStream errStream) {
        String cmd = tokens.get(0);
        
        if (cmd.equals("exit")) {
            System.exit(0);
        } 
        else if (cmd.equals("jobs")) {
            ArrayList<Job> toRemove = new ArrayList<>();
            Job currentJob = backgroundJobs.isEmpty() ? null : backgroundJobs.get(backgroundJobs.size() - 1);
            Job prevJob = backgroundJobs.size() < 2 ? null : backgroundJobs.get(backgroundJobs.size() - 2);

            for (Job job : backgroundJobs) {
                char marker = ' ';
                if (job == currentJob) marker = '+';
                else if (job == prevJob) marker = '-';

                if (job.process.isAlive()) {
                    outStream.printf("[%d]%c %-24s%s\n", job.id, marker, "Running", job.command);
                } else {
                    String cleanCmd = job.command;
                    if (cleanCmd.endsWith("&")) {
                        cleanCmd = cleanCmd.substring(0, cleanCmd.length() - 1).trim();
                    }
                    outStream.printf("[%d]%c %-24s%s\n", job.id, marker, "Done", cleanCmd);
                    toRemove.add(job);
                }
            }
            backgroundJobs.removeAll(toRemove);
        } 
        else if (cmd.equals("echo")) {
            for (int i = 1; i < tokens.size(); i++) {
                outStream.print(tokens.get(i));
                if (i < tokens.size() - 1) {
                    outStream.print(" ");
                }
            }
            outStream.println();
        } 
        else if (cmd.equals("pwd")) {
            outStream.println(currentDirectory);
        } 
        else if (cmd.equals("cd")) {
            if (tokens.size() > 1) {
                String path = tokens.get(1);
                if (path.equals("~")) {
                    path = System.getenv("HOME");
                }

                File dir;
                if (new File(path).isAbsolute()) {
                    dir = new File(path);
                } else {
                    dir = new File(currentDirectory, path);
                }

                if (dir.exists() && dir.isDirectory()) {
                    try {
                        currentDirectory = dir.getCanonicalPath();
                    } catch (Exception e) {}
                } else {
                    errStream.println("cd: " + path + ": No such file or directory");
                }
            }
        } 
        else if (cmd.equals("type")) {
            if (tokens.size() > 1) {
                String target = tokens.get(1);

                if (isBuiltin(target)) {
                    outStream.println(target + " is a shell builtin");
                } else {
                    String pathEnv = System.getenv("PATH");
                    if (pathEnv != null) {
                        String[] dirs = pathEnv.split(File.pathSeparator);
                        boolean found = false;

                        for (String dir : dirs) {
                            File file = new File(dir, target);
                            if (file.exists() && file.canExecute()) {
                                outStream.println(target + " is " + file.getAbsolutePath());
                                found = true;
                                break;
                            }
                        }

                        if (!found) {
                            errStream.println(target + ": not found");
                        }
                    } else {
                        errStream.println(target + ": not found");
                    }
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);
        currentDirectory = System.getProperty("user.dir");

        while (true) {

            ArrayList<Job> preRemove = new ArrayList<>();
            Job preCurr = backgroundJobs.isEmpty() ? null : backgroundJobs.get(backgroundJobs.size() - 1);
            Job prePrev = backgroundJobs.size() < 2 ? null : backgroundJobs.get(backgroundJobs.size() - 2);

            for (Job job : backgroundJobs) {
                if (!job.process.isAlive()) {
                    char marker = ' ';
                    if (job == preCurr) marker = '+';
                    else if (job == prePrev) marker = '-';
                    
                    String cleanCmd = job.command;
                    if (cleanCmd.endsWith("&")) cleanCmd = cleanCmd.substring(0, cleanCmd.length() - 1).trim();
                    System.out.printf("[%d]%c %-24s%s\n", job.id, marker, "Done", cleanCmd);
                    preRemove.add(job);
                }
            }
            backgroundJobs.removeAll(preRemove);

            System.out.print("$ ");
            
            if (!sc.hasNextLine()) {
                break;
            }
            
            String command = sc.nextLine();

            if (command.trim().isEmpty()) {
                continue;
            }

            ArrayList<String> tokens = new ArrayList<>();
            StringBuilder current = new StringBuilder();
            boolean inSingleQuotes = false;
            boolean inDoubleQuotes = false;
            boolean escaped = false;

            for (int i = 0; i < command.length(); i++) {
                char ch = command.charAt(i);

                if (escaped) {
                    current.append(ch);
                    escaped = false;
                    continue;
                }

                if (ch == '\\' && !inSingleQuotes) {
                    if (inDoubleQuotes) {
                        if (i + 1 < command.length()) {
                            char nextCh = command.charAt(i + 1);
                            if (nextCh == '$' || nextCh == '`' || nextCh == '"' || nextCh == '\\' || nextCh == '\n') {
                                escaped = true;
                                continue;
                            }
                        }
                        current.append(ch);
                        continue;
                    } else {
                        escaped = true;
                        continue;
                    }
                }

                if (ch == '\'' && !inDoubleQuotes) {
                    inSingleQuotes = !inSingleQuotes;
                } else if (ch == '"' && !inSingleQuotes) {
                    inDoubleQuotes = !inDoubleQuotes;
                } else if (ch == ' ' && !inSingleQuotes && !inDoubleQuotes) {
                    if (current.length() > 0) {
                        tokens.add(current.toString());
                        current.setLength(0);
                    }
                } else {
                    current.append(ch);
                }
            }

            if (current.length() > 0) {
                tokens.add(current.toString());
            }

            if (tokens.isEmpty()) continue;

            boolean runInBackground = false;
            if (tokens.get(tokens.size() - 1).equals("&")) {
                runInBackground = true;
                tokens.remove(tokens.size() - 1);
            }

            if (tokens.isEmpty()) continue;

            String redirectOut = null;
            String redirectErr = null;
            boolean appendOut = false;
            boolean appendErr = false;
            
            for (int i = tokens.size() - 2; i >= 0; i--) {
                if (tokens.get(i).equals(">") || tokens.get(i).equals("1>")) {
                    redirectOut = tokens.get(i + 1);
                    appendOut = false;
                    tokens.remove(i + 1);
                    tokens.remove(i);
                } else if (tokens.get(i).equals(">>") || tokens.get(i).equals("1>>")) {
                    redirectOut = tokens.get(i + 1);
                    appendOut = true;
                    tokens.remove(i + 1);
                    tokens.remove(i);
                } else if (tokens.get(i).equals("2>")) {
                    redirectErr = tokens.get(i + 1);
                    appendErr = false;
                    tokens.remove(i + 1);
                    tokens.remove(i);
                } else if (tokens.get(i).equals("2>>")) {
                    redirectErr = tokens.get(i + 1);
                    appendErr = true;
                    tokens.remove(i + 1);
                    tokens.remove(i);
                }
            }

            List<List<String>> pipelineCommands = new ArrayList<>();
            ArrayList<String> currentCmdTokens = new ArrayList<>();
            for (String t : tokens) {
                if (t.equals("|")) {
                    pipelineCommands.add(currentCmdTokens);
                    currentCmdTokens = new ArrayList<>();
                } else {
                    currentCmdTokens.add(t);
                }
            }
            pipelineCommands.add(currentCmdTokens);

            PrintStream outStream = System.out;
            if (redirectOut != null) {
                File outFile = new File(redirectOut);
                if (outFile.getParentFile() != null) {
                    outFile.getParentFile().mkdirs();
                }
                outStream = new PrintStream(new FileOutputStream(outFile, appendOut));
            }

            PrintStream errStream = System.err;
            if (redirectErr != null) {
                File errFile = new File(redirectErr);
                if (errFile.getParentFile() != null) {
                    errFile.getParentFile().mkdirs();
                }
                errStream = new PrintStream(new FileOutputStream(errFile, appendErr));
            }

            if (pipelineCommands.size() == 1) {
                ArrayList<String> singleTokens = (ArrayList<String>) pipelineCommands.get(0);
                String cmd = singleTokens.get(0);
                if (isBuiltin(cmd)) {
                    executeBuiltin(singleTokens, outStream, errStream);
                } else {
                    String pathEnv = System.getenv("PATH");
                    String[] dirs = pathEnv != null ? pathEnv.split(File.pathSeparator) : new String[0];
                    boolean found = false;

                    if (cmd.contains("/") || cmd.contains("\\")) {
                        File file = new File(cmd);
                        if (file.exists() && file.canExecute()) found = true;
                    }

                    if (!found) {
                        for (String dir : dirs) {
                            File file = new File(dir, cmd);
                            if (file.exists() && file.canExecute()) {
                                found = true;
                                break;
                            }
                        }
                    }

                    if (found) {
                        try {
                            ProcessBuilder pb = new ProcessBuilder(singleTokens);
                            pb.directory(new File(currentDirectory));
                            
                            if (redirectErr != null) {
                                if (appendErr) pb.redirectError(ProcessBuilder.Redirect.appendTo(new File(redirectErr)));
                                else pb.redirectError(new File(redirectErr));
                            } else {
                                pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                            }

                            if (redirectOut != null) {
                                if (appendOut) pb.redirectOutput(ProcessBuilder.Redirect.appendTo(new File(redirectOut)));
                                else pb.redirectOutput(new File(redirectOut));
                            } else {
                                pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                            }

                            Process process = pb.start();
                            
                            if (runInBackground) {
                                int jobId = backgroundJobs.size() + 1;
                                backgroundJobs.add(new Job(jobId, process, command));
                                System.out.println("[" + jobId + "] " + process.pid());
                            } else {
                                process.waitFor();
                            }
                        } catch (Exception e) {
                            errStream.println("Error executing command: " + e.getMessage());
                        }
                    } else {
                        errStream.println(cmd + ": command not found");
                    }
                }
            } 
            else if (pipelineCommands.size() == 2 && (isBuiltin(pipelineCommands.get(0).get(0)) || isBuiltin(pipelineCommands.get(1).get(0)))) {
                ArrayList<String> leftTokens = (ArrayList<String>) pipelineCommands.get(0);
                ArrayList<String> rightTokens = (ArrayList<String>) pipelineCommands.get(1);
                
                boolean leftIsBuiltin = isBuiltin(leftTokens.get(0));
                boolean rightIsBuiltin = isBuiltin(rightTokens.get(0));

                if (leftIsBuiltin && !rightIsBuiltin) {
                    try {
                        ProcessBuilder pb2 = new ProcessBuilder(rightTokens);
                        pb2.directory(new File(currentDirectory));
                        
                        if (redirectErr != null) {
                            if (appendErr) pb2.redirectError(ProcessBuilder.Redirect.appendTo(new File(redirectErr)));
                            else pb2.redirectError(new File(redirectErr));
                        } else {
                            pb2.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }

                        if (redirectOut != null) {
                            if (appendOut) pb2.redirectOutput(ProcessBuilder.Redirect.appendTo(new File(redirectOut)));
                            else pb2.redirectOutput(new File(redirectOut));
                        } else {
                            pb2.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }

                        Process p2 = pb2.start();
                        
                        PrintStream leftOut = new PrintStream(p2.getOutputStream());
                        executeBuiltin(leftTokens, leftOut, errStream);
                        leftOut.close(); 
                        
                        if (runInBackground) {
                            int jobId = backgroundJobs.size() + 1;
                            backgroundJobs.add(new Job(jobId, p2, command));
                            System.out.println("[" + jobId + "] " + p2.pid());
                        } else {
                            p2.waitFor();
                        }
                    } catch (Exception e) {
                        errStream.println("Error executing pipeline: " + e.getMessage());
                    }
                } else if (!leftIsBuiltin && rightIsBuiltin) {
                    try {
                        ProcessBuilder pb1 = new ProcessBuilder(leftTokens);
                        pb1.directory(new File(currentDirectory));
                        pb1.redirectOutput(ProcessBuilder.Redirect.DISCARD); 
                        
                        if (redirectErr != null) {
                            if (appendErr) pb1.redirectError(ProcessBuilder.Redirect.appendTo(new File(redirectErr)));
                            else pb1.redirectError(new File(redirectErr));
                        } else {
                            pb1.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }
                        
                        Process p1 = pb1.start();
                        executeBuiltin(rightTokens, outStream, errStream);
                        
                        if (runInBackground) {
                            int jobId = backgroundJobs.size() + 1;
                            backgroundJobs.add(new Job(jobId, p1, command));
                            System.out.println("[" + jobId + "] " + p1.pid());
                        } else {
                            p1.waitFor();
                        }
                    } catch (Exception e) {
                        errStream.println("Error executing pipeline: " + e.getMessage());
                    }
                } else {
                    PrintStream dummyOut = new PrintStream(new java.io.OutputStream() { public void write(int b){} });
                    executeBuiltin(leftTokens, dummyOut, errStream);
                    executeBuiltin(rightTokens, outStream, errStream);
                }
            } 
            else {
                try {
                    List<ProcessBuilder> builders = new ArrayList<>();
                    for (List<String> cmdArgs : pipelineCommands) {
                        ProcessBuilder pb = new ProcessBuilder(cmdArgs);
                        pb.directory(new File(currentDirectory));

                        if (redirectErr != null) {
                            if (appendErr) pb.redirectError(ProcessBuilder.Redirect.appendTo(new File(redirectErr)));
                            else pb.redirectError(new File(redirectErr));
                        } else {
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }
                        builders.add(pb);
                    }

                    ProcessBuilder lastPb = builders.get(builders.size() - 1);
                    if (redirectOut != null) {
                        if (appendOut) lastPb.redirectOutput(ProcessBuilder.Redirect.appendTo(new File(redirectOut)));
                        else lastPb.redirectOutput(new File(redirectOut));
                    } else {
                        lastPb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    }

                    List<Process> processes = ProcessBuilder.startPipeline(builders);
                    
                    if (runInBackground) {
                        Process lastProcess = processes.get(processes.size() - 1);
                        int jobId = backgroundJobs.size() + 1;
                        backgroundJobs.add(new Job(jobId, lastProcess, command));
                        System.out.println("[" + jobId + "] " + lastProcess.pid());
                    } else {
                        for (Process p : processes) {
                            p.waitFor();
                        }
                    }
                } catch (Exception e) {
                    errStream.println("Error executing pipeline: " + e.getMessage());
                }
            }

            if (redirectOut != null) {
                outStream.close();
            }
            if (redirectErr != null) {
                errStream.close();
            }
        }
        sc.close();
    }
}