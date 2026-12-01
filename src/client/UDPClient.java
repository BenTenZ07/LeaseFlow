
package client;

import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;

public class UDPClient {

    public static void main(String[] args) {

        String clientId = args.length > 0 ? args[0] : "client-002";
        int serverPort = 6767;

        try (DatagramSocket clientSocket = new DatagramSocket()) {

            InetAddress serverAddress =
                InetAddress.getByName("127.0.0.1");

            clientSocket.setSoTimeout(3000);

            // STEP 1: DISCOVER

            String discoverMessage = "DISCOVER|" + clientId;

            sendMessage(clientSocket, serverAddress, serverPort, discoverMessage);

            String offerResponse = receiveMessage(clientSocket);

            System.out.println("Server response: " + offerResponse);

            if (!offerResponse.startsWith("OFFER|")) {
                System.out.println("No IP offer received. Stopping.");
                return;
            }

            String offeredIP = offerResponse.split("\\|")[1];

            // STEP 2: REQUEST

            String requestMessage =
                "REQUEST|" + clientId + "|" + offeredIP;

            sendMessage(clientSocket, serverAddress, serverPort, requestMessage);

            String ackResponse = receiveMessage(clientSocket);

            System.out.println("Server response: " + ackResponse);

            // STEP 3: LEASE CONFIRMATION

            if (ackResponse.equals("ACK|" + offeredIP)) {

    System.out.println("\nDHCP PROCESS SUCCESSFUL!");
    System.out.println("Assigned IP: " + offeredIP);

    // Release the allocated IP
// Renew the allocated IP

String renewMessage = "RENEW|" + clientId;

sendMessage(
    clientSocket,
    serverAddress,
    serverPort,
    renewMessage
);

String renewResponse = receiveMessage(clientSocket);

System.out.println("Renewal response: " + renewResponse);
  //  String releaseMessage = "RELEASE|" + clientId;

   // sendMessage(
    //    clientSocket,
      //  serverAddress,
      //  serverPort,
      //  releaseMessage
   // );

   // String releaseResponse = receiveMessage(clientSocket);

   // System.out.println("Server response: " + releaseResponse);

} else {

    System.out.println("IP allocation failed.");
}

        } catch (Exception e) {
            System.out.println("Client error: " + e.getMessage());
        }
    }

    private static void sendMessage(
        DatagramSocket socket,
        InetAddress address,
        int port,
        String message
    ) throws Exception {

        byte[] data = message.getBytes(StandardCharsets.UTF_8);

        DatagramPacket packet = new DatagramPacket(
            data, data.length, address, port
        );

        socket.send(packet);

        System.out.println("Sent: " + message);
    }

    private static String receiveMessage(DatagramSocket socket)
        throws Exception {

        byte[] buffer = new byte[1024];

        DatagramPacket packet =
            new DatagramPacket(buffer, buffer.length);

        socket.receive(packet);

        return new String(
            packet.getData(),
            packet.getOffset(),
            packet.getLength(),
            StandardCharsets.UTF_8
        );
    }
}
