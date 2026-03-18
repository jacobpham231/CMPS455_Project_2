import java.util.Random;

public class AccessMatrix {
    private static final int MIN_SIZE = 3;
    private static final int MAX_SIZE = 7;
    private static final int MIN_REQUESTS_PER_THREAD = 5;
    private static final int MAX_REQUESTS_PER_THREAD = 10;

    // Permission values used for file-object columns in the access matrix.
    private enum FileRight {
        NONE, R, W, RW;

        // True when this permission includes read rights.
        boolean canRead() {
            return this == R || this == RW;
        }

        // True when this permission includes write rights.
        boolean canWrite() {
            return this == W || this == RW;
        }

        // Printable label used in matrix output.
        String label() {
            switch (this) {
                case R:
                    return "R";
                case W:
                    return "W";
                case RW:
                    return "R/W";
                default:
                    return "-";
            }
        }

        // Randomly choose a file right during matrix initialization.
        static FileRight random(Random rand) {
            FileRight[] values = FileRight.values();
            return values[rand.nextInt(values.length)];
        }
    }

    // File request type a domain can make.
    private enum Op {
        READ,
        WRITE
    }

    // Source of randomness for dimensions, rights, and request generation.
    private final Random rand = new Random();

    // n = number of domains, m = number of files.
    private int n;
    private int m;

    // Access matrix split into two logical regions:
    //  fileRights[domain][file]
    //  switchRights[domain][targetDomain]
    private FileRight[][] fileRights;
    private boolean[][] switchRights;

    // Simulated file contents and one synchronization lock per file.
    private String[] files;
    private Object[] fileLocks;

    public static void main(String[] args) {
        // Minimal task selector check from assignment instructions.
        if (args.length < 2 || !"-S".equals(args[0]) || !"1".equals(args[1])) {
            System.out.println("Usage: java AccessMatrix -S 1");
            return;
        }

        AccessMatrix sim = new AccessMatrix();
        sim.initialize();
        sim.printConfig();
        sim.printAccessMatrix();
        sim.runThreadedSimulation();
    }

    // this will  Create a random sizes and initializes all matrix/object structures.
    private void initialize() {
        n = randBetween(MIN_SIZE, MAX_SIZE);
        m = randBetween(MIN_SIZE, MAX_SIZE);
        initObjectsAndMatrix();
    }

    // Builds file arrays, lock objects, and randomly populates rights.
    private void initObjectsAndMatrix() {
        fileRights = new FileRight[n][m];
        switchRights = new boolean[n][n];
        files = new String[m];
        fileLocks = new Object[m];

        for (int fileIndex = 0; fileIndex < m; fileIndex++) {
            files[fileIndex] = "F" + (fileIndex + 1) + "_init";
            fileLocks[fileIndex] = new Object();
        }

        for (int domain = 0; domain < n; domain++) {
            for (int fileIndex = 0; fileIndex < m; fileIndex++) {
                fileRights[domain][fileIndex] = FileRight.random(rand);
            }

            for (int targetDomain = 0; targetDomain < n; targetDomain++) {
                // Self-switch cells are not meaningful (shown as N/A in printout).
                if (domain == targetDomain) {
                    switchRights[domain][targetDomain] = false;
                } else {
                    switchRights[domain][targetDomain] = rand.nextBoolean();
                }
            }
        }
    }

    // Prints generated dimensions for this run.
    private void printConfig() {
        System.out.println("N (Domains) = " + n);
        System.out.println("M (files) = " + m);
    }

    // Prints the full access matrix with file and domain columns.
    private void printAccessMatrix() {
        final int colWidth = 10;

        System.out.println("\nAccess Matrix:");
        System.out.printf("%-" + colWidth + "s", "Obj/Domain");

        for (int fileIndex = 0; fileIndex < m; fileIndex++) {
            System.out.printf("%-" + colWidth + "s", "F" + (fileIndex + 1));
        }

        for (int domain = 0; domain < n; domain++) {
            System.out.printf("%-" + colWidth + "s", "D" + (domain + 1));
        }
        System.out.println();

        for (int domain = 0; domain < n; domain++) {
            System.out.printf("%-" + colWidth + "s", "D" + (domain + 1));

            for (int fileIndex = 0; fileIndex < m; fileIndex++) {
                System.out.printf("%-" + colWidth + "s", fileRights[domain][fileIndex].label());
            }

            for (int targetDomain = 0; targetDomain < n; targetDomain++) {
                String value;
                if (domain == targetDomain) {
                    value = "N/A";
                } else {
                    value = switchRights[domain][targetDomain] ? "allow" : "deny";
                }
                System.out.printf("%-" + colWidth + "s", value);
            }

            System.out.println();
        }
    }

    // Helper for inclusive random range [min, max].
    private int randBetween(int min, int max) {
        return rand.nextInt(max - min + 1) + min;
    }

    // Arbitrator check for file requests.
    private boolean arbitratorFile(int domain, int fileIndex, Op op) {
        FileRight right = fileRights[domain][fileIndex];
        boolean allowed = (op == Op.READ) ? right.canRead() : right.canWrite();
        System.out.printf("[CHECK][ARBITRATOR][FILE] D%d -> %s F%d%n",
                domain + 1,
                op.name(),
                fileIndex + 1);
        System.out.printf("[DECISION][FILE] %s%n", allowed ? "ALLOWED" : "DENIED");
        return allowed;
    }

    // Arbitrator check for domain-switch requests.
    private boolean arbitratorSwitch(int domain, int targetDomain) {
        boolean allowed = switchRights[domain][targetDomain];
        System.out.printf("[CHECK][ARBITRATOR][SWITCH] D%d -> D%d%n",
                domain + 1,
                targetDomain + 1);
        System.out.printf("[DECISION][SWITCH] %s%n", allowed ? "ALLOWED" : "DENIED");
        return allowed;
    }

    // Performs the required CPU yields and logs when yielding starts.
    private void doYields(int times, String who) {
        System.out.printf("[YIELD START] %s yielding %d times%n", who, times);
        for (int i = 0; i < times; i++) {
            Thread.yield();
        }
    }

    // Executes one randomized request and returns the resulting current domain.
    private int performOneRequest(int threadId, int currentDomain) {
        int x = rand.nextInt(m + n); // x in [0, M+N)
        String who = "T" + (threadId + 1) + " (D" + (currentDomain + 1) + ")";

        // File request branch: x maps to a file column.
        if (x < m) {
            int fileIndex = x;
            Op op = rand.nextBoolean() ? Op.READ : Op.WRITE;
            System.out.printf("[REQUEST][FILE] %s requests %s on F%d%n",
                    who,
                    op.name(),
                    fileIndex + 1);

            if (arbitratorFile(currentDomain, fileIndex, op)) {
                // Locking enforces mutually exclusive file access in this checkpoint.
                synchronized (fileLocks[fileIndex]) {
                    if (op == Op.READ) {
                        System.out.printf("[ACCESS][FILE][READ] %s reading F%d (content = '%s')%n",
                                who,
                                fileIndex + 1,
                                files[fileIndex]);
                    } else {
                        String newContent = "F" + (fileIndex + 1) + "_updated_by_T" + (threadId + 1);
                        files[fileIndex] = newContent;
                        System.out.printf("[ACCESS][FILE][WRITE] %s writing F%d (new content = '%s')%n",
                                who,
                                fileIndex + 1,
                                newContent);
                    }

                    // Assignment requirement: yield while still holding lock.
                    doYields(randBetween(3, 7), who);
                }
            } else {
                // Assignment requirement: denied requests also yield.
                doYields(randBetween(3, 7), who);
            }

            // File requests do not change the current domain.
            return currentDomain;
        }

        // Domain-switch branch: x maps to one of the domain columns.
        int targetDomain = x - m;

        //These threads should not request switch to their current domain.
        while (targetDomain == currentDomain) {
            targetDomain = rand.nextInt(n);
        }

        System.out.printf("[REQUEST][SWITCH] %s requests switch to D%d%n", who, targetDomain + 1);

        if (arbitratorSwitch(currentDomain, targetDomain)) {
            System.out.printf("[ACCESS][SWITCH] %s switch allowed to D%d%n", who, targetDomain + 1);
            doYields(randBetween(3, 7), who);
            return targetDomain;
        }

        System.out.printf("[ACCESS][SWITCH] %s switch denied to D%d%n", who, targetDomain + 1);
        doYields(randBetween(3, 7), who);
        return currentDomain;
    }

    //This Creates one thread per domain and runs random request counts (>= 5).
    private void runThreadedSimulation() {
        Thread[] workers = new Thread[n];

        for (int domain = 0; domain < n; domain++) {
            final int threadId = domain;
            final int startDomain = domain;

            workers[domain] = new Thread(() -> {
                int currentDomain = startDomain;
                int requestCount = randBetween(MIN_REQUESTS_PER_THREAD, MAX_REQUESTS_PER_THREAD);

                System.out.printf("[THREAD START] T%d starts in D%d and will make %d requests%n",
                        threadId + 1,
                        startDomain + 1,
                        requestCount);

                for (int request = 0; request < requestCount; request++) {
                    System.out.printf("[REQUEST COUNT] T%d running request %d of %d%n",
                            threadId + 1,
                            request + 1,
                            requestCount);
                    currentDomain = performOneRequest(threadId, currentDomain);
                }

                System.out.printf("[THREAD END] T%d finished in D%d after %d requests%n",
                        threadId + 1,
                        currentDomain + 1,
                        requestCount);
            }, "DomainThread-" + (domain + 1));
        }

        for (Thread worker : workers) {
            worker.start();
        }

        for (Thread worker : workers) {
            try {
                worker.join();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                System.out.println("Main thread interrupted while waiting for workers.");
                break;
            }
        }

        System.out.println("[SIMULATION COMPLETE] All worker threads completed.");
    }
    // End of AccessMatrix class.
}