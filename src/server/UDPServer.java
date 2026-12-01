
package server;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

import manager.IPPoolManager;

public class UDPServer {

    public static void main(String[] args) {

        int port = 6767;

        IPPoolManager pool = new IPPoolManager();
MonitoringServer.start(pool);
        // Background lease expiration scheduler
        ScheduledExecutorService expiryScheduler =
            Executors.newSingleThreadScheduledExecutor();

        expiryScheduler.scheduleAtFixedRate(
            pool::expireLeases,
            1,
            1,
            TimeUnit.SECONDS
        );

        // Thread pool for handling client requests
        ExecutorService requestPool =
            Executors.newFixedThreadPool(4);

        try (DatagramSocket serverSocket =
                 new DatagramSocket(port)) {

            System.out.println("LeaseFlow DHCP Server started...");
            System.out.println("Listening on port: " + port);
            System.out.println("Worker threads: 4");

            while (true) {

                byte[] buffer = new byte[1024];

                DatagramPacket receivedPacket =
                    new DatagramPacket(buffer, buffer.length);

                serverSocket.receive(receivedPacket);

                // Copy request information before reusing the packet
                String message = new String(
                    receivedPacket.getData(),
                    receivedPacket.getOffset(),
                    receivedPacket.getLength(),
                    StandardCharsets.UTF_8
                );

                InetAddress clientAddress =
                    receivedPacket.getAddress();

                int clientPort = receivedPacket.getPort();

                // Assign request to a worker thread
                requestPool.submit(() -> {

                    handleRequest(
                        message,
                        clientAddress,
                        clientPort,
                        serverSocket,
                        pool
                    );

                });
            }

        } catch (Exception e) {

            System.out.println("Server error: " + e.getMessage());

        } finally {

            requestPool.shutdownNow();
            expiryScheduler.shutdownNow();
        }
    }

    private static void handleRequest(
        String message,
        InetAddress clientAddress,
        int clientPort,
        DatagramSocket serverSocket,
        IPPoolManager pool
    ) {

        try {

            String[] parts = message.split("\\|");

            String response = "NAK|Invalid message";

            if (parts.length >= 2) {

                String type = parts[0];
                String clientId = parts[1];

                if (type.equals("DISCOVER") && parts.length == 2) {

                    String ip = pool.offerAddress(clientId);

                    if (ip != null) {
                        response = "OFFER|" + ip;
                    } else {
                        response = "NAK|No IP addresses available";
                    }

                } else if (type.equals("REQUEST")
                        && parts.length == 3) {

                    String requestedIP = parts[2];

                    if (pool.isValidOffer(clientId, requestedIP)) {

                        String confirmedIP =
                            pool.confirmLease(clientId);

                        if (confirmedIP != null) {
                            response = "ACK|" + confirmedIP;
                        }

                    } else {
                        response = "NAK|Invalid IP request";
                    }

                } else if (type.equals("RENEW")
                        && parts.length == 2) {

                    if (pool.renewLease(clientId)) {

                        long remaining =
                            pool.getRemainingLeaseSeconds(clientId);

                        response = "RENEWED|" + remaining;

                    } else {
                        response = "NAK|No active lease to renew";
                    }

                } else if (type.equals("RELEASE")
                        && parts.length == 2) {

                    pool.releaseLease(clientId);
                    response = "RELEASED";
                }
            }

            byte[] responseData =
                response.getBytes(StandardCharsets.UTF_8);

            DatagramPacket responsePacket =
                new DatagramPacket(
                    responseData,
                    responseData.length,
                    clientAddress,
                    clientPort
                );

            // Protect concurrent sends through the shared socket
            synchronized (serverSocket) {
                serverSocket.send(responsePacket);
            }

            synchronized (System.out) {

                System.out.println("Received: " + message);
                System.out.println("Sent: " + response);

                pool.displayStatus();
            }

        } catch (Exception e) {

            System.out.println(
                "Request handling error: " + e.getMessage()
            );
        }
    }
}
