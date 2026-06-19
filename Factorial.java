import java.util.Scanner;

public class Factorial {

    public static long factorial(int n) {
        if (n < 0) {
            throw new IllegalArgumentException("Negative numbers are not allowed: " + n);
        }
        long result = 1;
        for (int i = 2; i <= n; i++) {
            result *= i;
        }
        return result;
    }

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        System.out.println("=== Factorial Calculator ===");

        while (true) {
            System.out.print("Enter a number (or -1 to exit): ");
            if (!scanner.hasNext()) {
                break;
            }
            if (!scanner.hasNextInt()) {
                System.out.println("Please enter a valid integer.");
                scanner.next();
                continue;
            }

            int n = scanner.nextInt();
            if (n == -1) {
                System.out.println("Goodbye!");
                break;
            }

            try {
                long result = factorial(n);
                System.out.println(n + "! = " + result);
            } catch (IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }

        scanner.close();
    }
}
