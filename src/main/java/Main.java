import java.io.File;
import java.io.InputStream;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) throws Exception {

        Scanner sc = new Scanner(System.in);
        String currentDirectory = System.getProperty("user.dir");

        while (true) {

            System.out.print("$ ");
            String command = sc.nextLine();

            // Ignore empty commands
            if (command.trim().isEmpty()) {
                continue;
            }

            if (command.equals("exit")) {
                break;
            } 
            else if (command.startsWith("echo ")) {
                String text = command.substring(5);
                boolean inSingleQuotes = false;
                boolean inDoubleQuotes = false;
                boolean escaped = false;
                StringBuilder result = new StringBuilder();

                for (int i = 0; i < text.length(); i++) {
                    char ch = text.charAt(i);

                    // If the previous character was a backslash outside double quotes
                    if (escaped) {
                        result.append(ch);
                        escaped = false;
                        continue;
                    }

                    // Handle backslash logic
                    if (ch == '\\' && !inSingleQuotes) {
                        if (inDoubleQuotes) {
                            // Check if the next character is one that should be escaped in double quotes
                            if (i + 1 < text.length()) {
                                char nextCh = text.charAt(i + 1);
                                if (nextCh == '$' || nextCh == '`' || nextCh == '"' || nextCh == '\\' || nextCh == '\n') {
                                    // Skip the backslash, append the escaped char on the next loop
                                    escaped = true; 
                                    continue;
                                }
                            }
                            // If it's not a special char, append the backslash literally
                            result.append(ch);
                            continue;
                        } else {
                            // Outside quotes entirely, it's always an escape
                            escaped = true;
                            continue;
                        }
                    }

                    // Toggle single quotes (only if we aren't inside double quotes)
                    if (ch == '\'' && !inDoubleQuotes) {
                        inSingleQuotes = !inSingleQuotes;
                        continue;
                    }
                    // Toggle double quotes (only if we aren't inside single quotes)
                    else if (ch == '"' && !inSingleQuotes) {
                        inDoubleQuotes = !inDoubleQuotes;
                        continue;
                    }

                    // Collapse spaces ONLY if we are completely outside of any quotes
                    if (!inSingleQuotes && !inDoubleQuotes && ch == ' ') {
                        if (result.length() > 0 && result.charAt(result.length() - 1) != ' ') {
                            result.append(' ');
                        }
                    } else {
                        result.append(ch);
                    }
                }

                System.out.println(result.toString().trim());
            } 
            else if (command.equals("pwd")) {
                System.out.println(currentDirectory);
            } 
            else if (command.startsWith("cd ")) {
                String path = command.substring(3);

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
                    currentDirectory = dir.getCanonicalPath();
                } else {
                    System.out.println("cd: " + path + ": No such file or directory");
                }
            } 
            else if (command.startsWith("type ")) {
                String cmd = command.substring(5);

                if (cmd.equals("echo") || cmd.equals("exit") || cmd.equals("type")
                        || cmd.equals("pwd") || cmd.equals("cd")) {
                    System.out.println(cmd + " is a shell builtin");
                } else {
                    String path = System.getenv("PATH");
                    String[] dirs = path.split(File.pathSeparator);
                    boolean found = false;

                    for (String dir : dirs) {
                        File file = new File(dir, cmd);

                        if (file.exists() && file.canExecute()) {
                            System.out.println(cmd + " is " + file.getAbsolutePath());
                            found = true;
                            break;
                        }
                    }

                    if (!found) {
                        System.out.println(cmd + ": not found");
                    }
                }
            } 
            else {
                // Tokenize external command handling quotes and escapes
                java.util.ArrayList<String> tokens = new java.util.ArrayList<>();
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

                String[] parts = tokens.toArray(new String[0]);

                if (parts.length == 0) continue;

                String program = parts[0];
                String path = System.getenv("PATH");
                String[] dirs = path.split(File.pathSeparator);
                boolean found = false;

                for (String dir : dirs) {
                    File file = new File(dir, program);

                    if (file.exists() && file.canExecute()) {
                        found = true;

                        try {
                            ProcessBuilder pb = new ProcessBuilder(parts);
                            pb.directory(new File(currentDirectory));

                            Process process = pb.start();

                            InputStream is = process.getInputStream();
                            Scanner output = new Scanner(is);

                            while (output.hasNextLine()) {
                                System.out.println(output.nextLine());
                            }

                            process.waitFor();
                            output.close();
                        } catch (Exception e) {
                            System.out.println("Error executing command: " + e.getMessage());
                        }
                        break;
                    }
                }

                if (!found) {
                    System.out.println(program + ": command not found");
                }
            }
        }
        sc.close();
    }
}