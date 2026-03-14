import java.util.Random;

public class AccessMatrix {
    private static final int MIN_SIZE = 3;
    private static final int MAX_SIZE = 7;

    private final Random rand = new Random();
    private int n;
    private int m;

    public static void main(String[] args) {
        if (args.length < 2 || !"-S".equals(args[0]) || !"1".equals(args[1])) {
            System.out.println("Usage: java AccessMatrix -S 1");
            return;
        }

        AccessMatrix sim = new AccessMatrix();
        sim.initialize();
        sim.printConfig();
    }

    private void initialize() {
        n = randBetween(MIN_SIZE, MAX_SIZE);
        m = randBetween(MIN_SIZE, MAX_SIZE);
    }

    private void printConfig() {
        System.out.println("N (Domains) = " + n);
        System.out.println("M (files) = " + m);
    }

    private int randBetween(int min, int max) {
        return rand.nextInt(max - min + 1) + min;
    }
}
