import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class Task2 {

    // initialize the range for domains/file objects
    private static final int MIN_COUNT = 3;
    private static final int MAX_COUNT = 7;
    private static final int REQUESTS_PER_THREAD = 5;

    // words to write into files
    private static final String[] WORDS = {
            "Charles", "Ilia", "Alex", "Volkanovski", "Petr", "Jiri", "Michael"
    };

    // maps random pick [0,3] directly to a permission value
    private static final Permission[] PERM_VALUES = {
            Permission.NONE, Permission.READ, Permission.WRITE, Permission.READ_WRITE
    };

    public static void main(String[] args) {
        // initialize the seed
        long seed = System.currentTimeMillis();

        // check if the user entered a seed in the command line
        if (args.length > 0) {
            try {
                seed = Long.parseLong(args[0]);
            } catch (NumberFormatException e) {
                System.out.println("Invalid seed provided. Using current time.");
            }
        }

        Random random = new Random(seed); // randomly pick numbers using the seed

        // randomly generate number of domains and file objects
        int domainCount = randBetween(random, MIN_COUNT, MAX_COUNT);
        int objectCount = randBetween(random, MIN_COUNT, MAX_COUNT);

        // set up file objects
        List<FileObject> files = new ArrayList<>();
        for (int i = 0; i < objectCount; i++) {
            files.add(new FileObject());
        }

        // set up one access list per file object
        List<FileAccessList> fileAccessLists = new ArrayList<>();
        for (int i = 0; i < objectCount; i++) {
            fileAccessLists.add(new FileAccessList(i + 1));
        }

        // set up one access list per domain
        List<DomainAccessList> domainAccessLists = new ArrayList<>();
        for (int i = 0; i < domainCount; i++) {
            domainAccessLists.add(new DomainAccessList(i + 1));
        }

        // fill the access lists using the same random order as capability list generation
        generateAccessLists(fileAccessLists, domainAccessLists, objectCount, domainCount, random);

        // print out the type of access list used as well as the domain and file object counts
        System.out.println("Access control scheme: Access List");
        System.out.println("Domain Count: " + domainCount);
        System.out.println("Object Count: " + objectCount);
        printAccessLists(fileAccessLists, domainAccessLists);

        // create the arbitrator to check permissions
        Arbitrator arbitrator = new Arbitrator(fileAccessLists, domainAccessLists);

        // set up threads to manage the domains
        List<Thread> threads = new ArrayList<>();
        for (int i = 0; i < domainCount; i++) {
            Agent agent = new Agent(i, i + 1, files, arbitrator, objectCount, domainCount, seed + i * 100);
            Thread t = new Thread(agent);
            threads.add(t);
        }

        // start all the threads
        for (Thread t : threads) {
            t.start();
        }
        // wait for all the threads to finish
        for (Thread t : threads) {
            try {
                t.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }

        // print ending messages
        System.out.println("No threads ready or runnable, and no pending interrupts.");
        System.out.println("Assuming the program completed.");
        System.out.println("Machine halting!");
    }

    // generate a random number in the given range
    private static int randBetween(Random random, int min, int max) {
        return random.nextInt(max - min + 1) + min;
    }

    // generate access lists for each file object and domain
    private static void generateAccessLists(List<FileAccessList> fileAccessLists,
                                             List<DomainAccessList> domainAccessLists,
                                             int fileCount, int domainCount, Random random) {
        for (int domainId = 1; domainId <= domainCount; domainId++) {
            // assign random permissions for each file object
            for (int fileId = 1; fileId <= fileCount; fileId++) {
                int pick = random.nextInt(4);
                // set up permissions
                Permission permission = PERM_VALUES[pick];
                // add to the file's access list if permission is not none
                if (permission != Permission.NONE) {
                    fileAccessLists.get(fileId - 1).addEntry(domainId, permission);
                }
            }

            // assign random permissions for switching to other domains
            for (int targetDomainId = 1; targetDomainId <= domainCount; targetDomainId++) {
                if (targetDomainId == domainId) {
                    continue; // a domain cannot switch to itself
                }
                // randomly allow domainId to switch into targetDomainId
                if (random.nextBoolean()) {
                    domainAccessLists.get(targetDomainId - 1).addAllowedSwitcher(domainId);
                }
            }
        }
    }

    // print out the access lists for all file objects and domains
    private static void printAccessLists(List<FileAccessList> fileAccessLists, List<DomainAccessList> domainAccessLists) {
        for (FileAccessList fal : fileAccessLists) {
            System.out.print("F" + fal.getFileId() + " --> ");

            List<String> entries = new ArrayList<>();
            for (Map.Entry<Integer, Permission> entry : fal.getEntries().entrySet()) {
                entries.add("D" + entry.getKey() + ":" + entry.getValue().toDisplay());
            }
            System.out.println(String.join(", ", entries));
        }

        // print domain access lists
        for (DomainAccessList dal : domainAccessLists) {
            List<Integer> switchers = dal.getAllowedSwitchers();
            if (switchers.isEmpty()) {
                continue;
            }

            System.out.print("D" + dal.getDomainId() + " --> ");

            List<String> entries = new ArrayList<>();
            for (int fromDomain : switchers) {
                entries.add("D" + fromDomain + ":allow");
            }
            System.out.println(String.join(", ", entries));
        }
        System.out.println();
    }

    // list of permissions
    enum Permission {
        NONE,
        READ,
        WRITE,
        READ_WRITE;

        public boolean canRead() {
            return this == READ || this == READ_WRITE;
        }

        public boolean canWrite() {
            return this == WRITE || this == READ_WRITE;
        }

        public String toDisplay() {
            switch (this) {
                case READ:
                    return "R";
                case WRITE:
                    return "W";
                case READ_WRITE:
                    return "R/W";
                default:
                    return "";
            }
        }
    }

    // access list for a file object
    static class FileAccessList {
        private final int fileId;
        private final Map<Integer, Permission> entries;

        // initialize with the file id and an empty entry map
        FileAccessList(int fileId) {
            this.fileId = fileId;
            this.entries = Collections.synchronizedMap(new LinkedHashMap<>());
        }
        public int getFileId() {
            return fileId;
        }

        // add a permission entry for the domain
        public void addEntry(int domainId, Permission permission) {
            entries.put(domainId, permission);
        }

        // get the permission for the domain
        public Permission getPermission(int domainId) {
            return entries.getOrDefault(domainId, Permission.NONE);
        }

        // return a copy of all entries in insertion order
        public Map<Integer, Permission> getEntries() {
            synchronized (entries) {
                return new LinkedHashMap<>(entries);
            }
        }
    }

    // access list for a domain
    static class DomainAccessList {
        private final int domainId;
        private final List<Integer> allowedSwitchers;

        // initialize with the domain id and an empty switcher list
        DomainAccessList(int domainId) {
            this.domainId = domainId;
            this.allowedSwitchers = Collections.synchronizedList(new ArrayList<>());
        }
        public int getDomainId() {
            return domainId;
        }

        // record that fromDomainId is allowed to switch into this domain
        public void addAllowedSwitcher(int fromDomainId) {
            allowedSwitchers.add(fromDomainId);
        }

        // check if fromDomainId is allowed to switch into this domain
        public boolean canSwitch(int fromDomainId) {
            synchronized (allowedSwitchers) {
                return allowedSwitchers.contains(fromDomainId);
            }
        }

        // return a copy of the allowed switcher list
        public List<Integer> getAllowedSwitchers() {
            synchronized (allowedSwitchers) {
                return new ArrayList<>(allowedSwitchers);
            }
        }
    }

    // represent one file object
    static class FileObject {
        private String content;
        private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock(true);

        // initialize the file with empty content
        FileObject() {
            this.content = "";
        }

        // read from the file using the read lock
        public String read() {
            lock.readLock().lock();
            try {
                return content;
            } finally {
                lock.readLock().unlock();
            }
        }

        // write into the file using the write lock
        public void write(String word) {
            lock.writeLock().lock();
            try {
                content = word;
            } finally {
                lock.writeLock().unlock();
            }
        }
    }

    // arbitrator checks if a thread is allowed to do an action using access lists
    static class Arbitrator {
        private final List<FileAccessList> fileAccessLists;
        private final List<DomainAccessList> domainAccessLists;

        // initialize the arbitrator with all access lists
        Arbitrator(List<FileAccessList> fileAccessLists, List<DomainAccessList> domainAccessLists) {
            this.fileAccessLists = fileAccessLists;
            this.domainAccessLists = domainAccessLists;
        }

        // check if the current domain can read the file
        public synchronized boolean canRead(int domainId, int fileId) {
            Permission permission = fileAccessLists.get(fileId - 1).getPermission(domainId);
            return permission.canRead();
        }

        // check if the current domain can write to the file
        public synchronized boolean canWrite(int domainId, int fileId) {
            Permission permission = fileAccessLists.get(fileId - 1).getPermission(domainId);
            return permission.canWrite();
        }

        // check if the current domain can switch to the target domain
        public synchronized boolean canSwitch(int domainId, int targetDomainId) {
            return domainAccessLists.get(targetDomainId - 1).canSwitch(domainId);
        }
    }

    // agent represents one thread running in the system
    static class Agent implements Runnable {
        private final int threadId;
        private int currentDomain;
        private final List<FileObject> files;
        private final Arbitrator arbitrator;
        private final int objectCount;
        private final int domainCount;
        private final Random random;

        // initialize the thread, domain, files, arbitrator, and random seed
        Agent(int threadId, int startingDomain, List<FileObject> files,
              Arbitrator arbitrator, int objectCount, int domainCount, long seed) {
            this.threadId = threadId;
            this.currentDomain = startingDomain;
            this.files = files;
            this.arbitrator = arbitrator;
            this.objectCount = objectCount;
            this.domainCount = domainCount;
            this.random = new Random(seed);
        }

        @Override
        public void run() {
            for (int i = 0; i < REQUESTS_PER_THREAD; i++) {
                // generate a random object choice
                int x = random.nextInt(objectCount + domainCount);

                // if x points to a file object
                if (x < objectCount) {
                    int fileId = x + 1;
                    int y = random.nextInt(2); // 0 means read and 1 means write

                    if (y == 0) {
                        attemptRead(fileId);
                    } else {
                        attemptWrite(fileId);
                    }

                    // yield after file access
                    yieldThread();
                } else {
                    // otherwise try to switch to another domain
                    int targetDomain = x - objectCount + 1;
                    attemptSwitch(targetDomain);

                    // randomly yield after switching
                    if (random.nextBoolean()) {
                        yieldThread();
                    }
                }

                // print that the operation is complete
                System.out.println(formatPrefix() + " Operation Complete.");
            }
        }

        // try to read from the file
        private void attemptRead(int fileId) {
            System.out.println(formatPrefix() + " Attempting to read resource: F" + fileId);

            if (!arbitrator.canRead(currentDomain, fileId)) {
                System.out.println(formatPrefix() + " Operation failed, permission denied");
                return;
            }

            String value = files.get(fileId - 1).read();
            System.out.println(formatPrefix() + " Resource F" + fileId + " contains " + value);
        }

        // try to write into the file
        private void attemptWrite(int fileId) {
            System.out.println(formatPrefix() + " Attempting to write resource: F" + fileId);

            if (!arbitrator.canWrite(currentDomain, fileId)) {
                System.out.println(formatPrefix() + " Operation failed, permission denied");
                return;
            }

            String word = WORDS[random.nextInt(WORDS.length)];
            files.get(fileId - 1).write(word);
            System.out.println(formatPrefix() + " Writing '" + word + "' to resource F" + fileId);
        }

        // try to switch to another domain
        private void attemptSwitch(int targetDomain) {
            System.out.println(formatPrefix() + " Attempting to switch from D" + currentDomain + " to D" + targetDomain + ".");

            if (targetDomain == currentDomain || !arbitrator.canSwitch(currentDomain, targetDomain)) {
                System.out.println(formatPrefix() + " Operation failed, permission denied");
                return;
            }

            currentDomain = targetDomain;
            System.out.println(formatPrefix() + " Switched to D" + currentDomain);
        }

        // make the thread yield for a random number of times
        private void yieldThread() {
            int count = randBetween(random, 3, 7);
            System.out.println(formatPrefix() + " Yielding " + count + " times");
            for (int i = 0; i < count; i++) {
                Thread.yield();
                try {
                    Thread.sleep(20);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }

        // format the thread output
        private String formatPrefix() {
            return "[Thread: " + threadId + "(D" + currentDomain + ")]";
        }
    }
}
