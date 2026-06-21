package com.factorial;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.*;

import java.util.Scanner;

/**
 * SQS-based Factorial Producer.
 *
 * Sends numbers to the input queue for the consumer to process.
 * Also reads results from the output queue.
 *
 * Usage:
 *   java -cp factorial-sqs.jar com.factorial.FactorialProducer [--region us-east-1]
 */
public class FactorialProducer {

    private static final String INPUT_QUEUE = "factorial-input";
    private static final String OUTPUT_QUEUE = "factorial-output";

    public static void main(String[] args) {
        String regionStr = getArg(args, "--region", System.getenv().getOrDefault("AWS_REGION", "us-east-1"));
        Region region = Region.of(regionStr);

        System.out.println("=== Factorial SQS Producer ===");
        System.out.println("Region: " + region);

        try (SqsClient sqs = SqsClient.builder()
                .region(region)
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build()) {

            String inputUrl = getOrCreateQueue(sqs, INPUT_QUEUE);
            String outputUrl = getOrCreateQueue(sqs, OUTPUT_QUEUE);

            System.out.println("Input queue:  " + inputUrl);
            System.out.println("Output queue: " + outputUrl);
            System.out.println("\nEnter numbers to compute factorial (or 'read' to check results, 'quit' to exit):\n");

            Scanner scanner = new Scanner(System.in);
            while (true) {
                System.out.print("> ");
                if (!scanner.hasNextLine()) break;
                String line = scanner.nextLine().trim();

                if (line.equalsIgnoreCase("quit") || line.equalsIgnoreCase("exit")) {
                    System.out.println("Goodbye!");
                    break;
                }

                if (line.equalsIgnoreCase("read")) {
                    readResults(sqs, outputUrl);
                    continue;
                }

                if (line.isEmpty()) continue;

                // Send the number to the input queue
                sqs.sendMessage(SendMessageRequest.builder()
                        .queueUrl(inputUrl)
                        .messageBody(line)
                        .build());
                System.out.println("  Sent '" + line + "' to input queue. Type 'read' to check results.");
            }
            scanner.close();
        } catch (SqsException e) {
            System.err.println("SQS error: " + e.awsErrorDetails().errorMessage());
            System.exit(1);
        }
    }

    private static void readResults(SqsClient sqs, String outputUrl) {
        ReceiveMessageRequest req = ReceiveMessageRequest.builder()
                .queueUrl(outputUrl)
                .maxNumberOfMessages(10)
                .waitTimeSeconds(5)
                .build();

        var messages = sqs.receiveMessage(req).messages();
        if (messages.isEmpty()) {
            System.out.println("  No results yet (consumer may not be running or still processing).");
            return;
        }
        for (var msg : messages) {
            System.out.println("  RESULT: " + msg.body());
            sqs.deleteMessage(DeleteMessageRequest.builder()
                    .queueUrl(outputUrl)
                    .receiptHandle(msg.receiptHandle())
                    .build());
        }
    }

    private static String getOrCreateQueue(SqsClient sqs, String queueName) {
        try {
            return sqs.getQueueUrl(GetQueueUrlRequest.builder()
                    .queueName(queueName)
                    .build()).queueUrl();
        } catch (QueueDoesNotExistException e) {
            System.out.println("Creating queue: " + queueName);
            return sqs.createQueue(CreateQueueRequest.builder()
                    .queueName(queueName)
                    .build()).queueUrl();
        }
    }

    private static String getArg(String[] args, String key, String defaultVal) {
        for (int i = 0; i < args.length - 1; i++) {
            if (args[i].equals(key)) {
                return args[i + 1];
            }
        }
        return defaultVal;
    }
}
