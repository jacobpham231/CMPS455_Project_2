import java.util.*;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public class Task3 {

    // initialize the range for domains and file objects
    private static final int MIN_COUNT = 3;
    private static final int MAX_COUNT = 7;
    private static final int REQUESTS_PER_THREAD = 5; // number of requests each thread makes

    // words to use when writing into the file
    private static final String[] WORDS = {
            "Blue", "Green", "Orange", "Pink", "Red", "Purple", "Yellow"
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
            files.add(new FileObject(i + 1));
        }

        // set up the domains
        List<Domain> domains = new ArrayList<>();
        for (int i = 0; i < domainCount; i++) {
            domains.add(new Domain(i + 1));
        }

        // fill each domain with a random capability list
        generateCapabilityLists(domains, objectCount, domainCount, random);

        // print out the type of access list used as well as the domain and file object counts
        System.out.println("Access control scheme: Capability List");
        System.out.println("Domain Count: " + domainCount);
        System.out.println("Object Count: " + objectCount);
        printCapabilityLists(domains);

        // create the arbitrator to check permissions
        Arbitrator arbitrator = new Arbitrator(domains);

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

    // generate random capability lists for each domain
    private static void generateCapabilityLists(List<Domain> domains, int fileCount, int domainCount, Random random) {
        for (Domain domain : domains) {

            // assign random permissions for file objects
            for (int f = 1; f <= fileCount; f++) {
                int pick = random.nextInt(4);

                // set up permissions
                Permission permission;
                switch (pick) {
                    case 0:
                        permission = Permission.NONE;
                        break;
                    case 1:
                        permission = Permission.READ;
                        break;
                    case 2:
                        permission = Permission.WRITE;
                        break;
                    default:
                        permission = Permission.READ_WRITE;
                        break;
                }

                // add the file capability if permission is not none
                if (permission != Permission.NONE) {
                    domain.addCapability(new Capability(ObjectType.FILE, f, permission));
                }
            }

            // assign random permissions for switching to other domains
            for (int d = 1; d <= domainCount; d++) {
                if (d == domain.getId()) {
                    continue; // a domain cannot switch to itself
                }

                // randomly allow switching to another domain
                if (random.nextBoolean()) {
                    domain.addCapability(new Capability(ObjectType.DOMAIN, d, Permission.ALLOW));
                }
            }
        }
    }

    // print out the capability list
    private static void printCapabilityLists(List<Domain> domains) {
        for (Domain domain : domains) {
            System.out.print("D" + domain.getId() + " --> ");

            // store each capability entry as a string before printing
            List<String> entries = new ArrayList<>();
            for (Capability cap : domain.getCapabilities()) {
                if (cap.type == ObjectType.FILE) {
                    entries.add("F" + cap.objectId + ":" + cap.permission.toDisplay());
                } else {
                    entries.add("D" + cap.objectId + ":allow");
                }
            }

            // print all entries for this domain on one line
            System.out.println(String.join(", ", entries));
        }
        System.out.println();
    }

    // types of objects in the system
    enum ObjectType {
        FILE,
        DOMAIN
    }

    // list of permissions
    enum Permission {
        NONE,
        READ,
        WRITE,
        READ_WRITE,
        ALLOW;

        // check if the permission allows reading
        public boolean canRead() {
            return this == READ || this == READ_WRITE;
        }

        // check if the permission allows writing
        public boolean canWrite() {
            return this == WRITE || this == READ_WRITE;
        }

        // check if the permission allows switching domains
        public boolean canSwitch() {
            return this == ALLOW;
        }

        // convert the permission into output format
        public String toDisplay() {
            switch (this) {
                case READ:
                    return "R";
                case WRITE:
                    return "W";
                case READ_WRITE:
                    return "R/W";
                case ALLOW:
                    return "allow";
                default:
                    return "";
            }
        }
    }

    // store one capability entry with object type, id, and permission
    static class Capability {
        ObjectType type;
        int objectId;
        Permission permission;

        // initialize one capability entry
        Capability(ObjectType type, int objectId, Permission permission) {
            this.type = type;
            this.objectId = objectId;
            this.permission = permission;
        }
    }

    // represent one domain and its capability list
    static class Domain {
        private final int id;
        private final List<Capability> capabilities;

        // initialize the domain id and its capability list
        Domain(int id) {
            this.id = id;
            this.capabilities = Collections.synchronizedList(new ArrayList<>());
        }

        // return the domain id
        public int getId() {
            return id;
        }

        // add a capability to the domain's list
        public void addCapability(Capability capability) {
            capabilities.add(capability);
        }

        // return a copy of the domain's capability list
        public List<Capability> getCapabilities() {
            synchronized (capabilities) {
                return new ArrayList<>(capabilities);
            }
        }

        // find the permission for a given object
        public Permission getPermission(ObjectType type, int objectId) {
            synchronized (capabilities) {
                for (Capability cap : capabilities) {
                    if (cap.type == type && cap.objectId == objectId) {
                        return cap.permission;
                    }
                }
            }
            return Permission.NONE; // return none if the object is not found
        }
    }

    // represent one file object
    static class FileObject {
        private final int id;
        private String content;
        private final ReentrantReadWriteLock lock = new ReentrantReadWriteLock(true);

        // initialize the file id and empty content
        FileObject(int id) {
            this.id = id;
            this.content = "";
        }

        // return the file id
        public int getId() {
            return id;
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

    // arbitrator checks if a thread is allowed to do an action
    static class Arbitrator {
        private final List<Domain> domains;

        // initialize the arbitrator with all domains
        Arbitrator(List<Domain> domains) {
            this.domains = domains;
        }

        // check if the current domain can read the file
        public synchronized boolean canRead(int domainId, int fileId) {
            Permission permission = domains.get(domainId - 1).getPermission(ObjectType.FILE, fileId);
            return permission.canRead();
        }

        // check if the current domain can write to the file
        public synchronized boolean canWrite(int domainId, int fileId) {
            Permission permission = domains.get(domainId - 1).getPermission(ObjectType.FILE, fileId);
            return permission.canWrite();
        }

        // check if the current domain can switch to the target domain
        public synchronized boolean canSwitch(int domainId, int targetDomainId) {
            Permission permission = domains.get(domainId - 1).getPermission(ObjectType.DOMAIN, targetDomainId);
            return permission.canSwitch();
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
            // each thread makes 5 requests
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