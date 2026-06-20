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

            if (command.equals("exit")) {
                break;
            }

            else if (command.startsWith("echo ")) {

    String text = command.substring(5);

    boolean inQuotes = false;
    StringBuilder result = new StringBuilder();

    for (int i = 0; i < text.length(); i++) {

        char ch = text.charAt(i);

        if (ch == '\'') {
            inQuotes = !inQuotes;
            continue;
        }

        if (!inQuotes && ch == ' ') {

            if (result.length() > 0 &&
                result.charAt(result.length() - 1) != ' ') {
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
                    System.out.println(
                            "cd: " + path + ": No such file or directory");
                }
            }

            else if (command.startsWith("type ")) {

                String cmd = command.substring(5);

                if (cmd.equals("echo")
                        || cmd.equals("exit")
                        || cmd.equals("type")
                        || cmd.equals("pwd")
                        || cmd.equals("cd")) {

                    System.out.println(cmd + " is a shell builtin");
                }

                else {

                    String path = System.getenv("PATH");
                    String[] dirs = path.split(File.pathSeparator);

                    boolean found = false;

                    for (String dir : dirs) {

                        File file = new File(dir, cmd);

                        if (file.exists() && file.canExecute()) {

                            System.out.println(
                                    cmd + " is " + file.getAbsolutePath());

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

                  String[] parts;

                if (command.contains("'")) {

             int firstQuote = command.indexOf('\'');

             int lastQuote = command.lastIndexOf('\'');

            String before = command.substring(0, firstQuote).trim();

            String quoted = command.substring(
            firstQuote + 1,
            lastQuote
            );

            String[] beforeParts = before.split(" ");

            parts = new String[beforeParts.length + 1];

            for (int i = 0; i < beforeParts.length; i++) {
            parts[i] = beforeParts[i];
            }

            parts[beforeParts.length] = quoted;

            } else {

             parts = command.split(" ");
                }
                String program = parts[0];

                String path = System.getenv("PATH");
                String[] dirs = path.split(File.pathSeparator);

                boolean found = false;

                for (String dir : dirs) {

                    File file = new File(dir, program);

                    if (file.exists() && file.canExecute()) {

                        found = true;

                        ProcessBuilder pb = new ProcessBuilder(parts);

                        pb.directory(new File(currentDirectory));

                        Process process = pb.start();

                        InputStream is = process.getInputStream();

                        Scanner output = new Scanner(is);

                        while (output.hasNextLine()) {
                            System.out.println(output.nextLine());
                        }

                        process.waitFor();
                        break;
                    }
                }

                if (!found) {
                    System.out.println(program + ": command not found");
                }
            }
        }
    }
}