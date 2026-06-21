package com.factorial;

import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.*;

import java.util.List;

/**
 * SQS-based Factorial Consumer.
 *
 * Polls an input queue for numbers, computes their factorial,
 * and sends the result to an output queue.
 *
 * Environment variables required:
 *   AWS_ACCESS_KEY_ID, AWS_SECRET_ACCESS_KEY, AWS_REGION (default: us-east-1)
 *
 * Usage:
 *   java -jar factorial-sqs.jar [--region us-east-1]
 */
public class FactorialConsumer {

    private static final String INPUT_QUEUE = "factorial-input";
    private static final String OUTPUT_QUEUE = "factorial-output";

    public static void main(String[] args) {
        String regionStr = getArg(args, "--region", System.getenv().getOrDefault("AWS_REGION", "us-east-1"));
        Region region = Region.of(regionStr);

        System.out.println("=== Factorial SQS Consumer ===");
        System.out.println("Region: " + region);

        try (SqsClient sqs = SqsClient.builder()
                .region(region)
                .credentialsProvider(DefaultCredentialsProvider.create())
                .build()) {

            String inputUrl = getOrCreateQueue(sqs, INPUT_QUEUE);
            String outputUrl = getOrCreateQueue(sqs, OUTPUT_QUEUE);

            System.out.println("Input queue:  " + inputUrl);
            System.out.println("Output queue: " + outputUrl);
            System.out.println("Polling for messages... (Ctrl+C to stop)\n");

            while (true) {
                ReceiveMessageRequest receiveReq = ReceiveMessageRequest.builder()
                        .queueUrl(inputUrl)
                        .maxNumberOfMessages(10)
                        .waitTimeSeconds(20)  // long polling
                        .build();

                List<Message> messages = sqs.receiveMessage(receiveReq).messages();

                for (Message msg : messages) {
                    String body = msg.body().trim();
                    System.out.println("[received] " + body);

                    String result = processMessage(body);
                    System.out.println("[result]   " + result);

                    // Send result to output queue
                    sqs.sendMessage(SendMessageRequest.builder()
                            .queueUrl(outputUrl)
                            .messageBody(result)
                            .build());

                    // Delete processed message from input queue
                    sqs.deleteMessage(DeleteMessageRequest.builder()
                            .queueUrl(inputUrl)
                            .receiptHandle(msg.receiptHandle())
                            .build());
                }
            }
        } catch (SqsException e) {
            System.err.println("SQS error: " + e.awsErrorDetails().errorMessage());
            System.exit(1);
        }
    }

    private static String processMessage(String body) {
        try {
            int n = Integer.parseInt(body);
            if (n < 0) {
                return "ERROR: Negative numbers not allowed: " + n;
            }
            if (n > 20) {
                return "ERROR: Number too large (max 20 to avoid overflow): " + n;
            }
            long result = factorial(n);
            return n + "! = " + result;
        } catch (NumberFormatException e) {
            return "ERROR: Not a valid integer: " + body;
        }
    }

    private static long factorial(int n) {
        long result = 1;
        for (int i = 2; i <= n; i++) {
            result *= i;
        }
        return result;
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
