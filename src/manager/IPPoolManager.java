
package manager;

import java.util.*;
import database.DatabaseManager;

public class IPPoolManager {

    private Queue<String> availableIPs = new LinkedList<>();

    private Map<String, String> offeredIPs = new HashMap<>();

    private Map<String, String> activeLeases = new HashMap<>();

    private Map<String, Long> leaseExpiry = new HashMap<>();

    private final DatabaseManager database = new DatabaseManager();

    private static final long LEASE_DURATION_MS = 2 * 60 * 1000;

    public IPPoolManager() {

        for (int i = 100; i <= 110; i++) {
            availableIPs.add("192.168.10." + i);
        }

        // Restore previously saved active leases
        List<String[]> savedLeases = database.loadActiveLeases();

        for (String[] lease : savedLeases) {

            String clientId = lease[0];
            String ip = lease[1];
            long expiry = Long.parseLong(lease[2]);

            if (availableIPs.remove(ip)) {

                activeLeases.put(clientId, ip);
                leaseExpiry.put(clientId, expiry);

                System.out.println(
                    "Restored lease: " + clientId + " -> " + ip
                );
            }
        }

        database.deleteExpiredLeases();

        System.out.println(
            "Restored " + activeLeases.size() + " active leases."
        );
    }

    // Remove expired leases

    private void removeExpiredLeases() {

        long currentTime = System.currentTimeMillis();

        Iterator<Map.Entry<String, Long>> iterator =
            leaseExpiry.entrySet().iterator();

        while (iterator.hasNext()) {

            Map.Entry<String, Long> entry = iterator.next();

            if (currentTime >= entry.getValue()) {

                String clientId = entry.getKey();

                String ip = activeLeases.remove(clientId);

                if (ip != null) {

                    availableIPs.add(ip);

                    database.deleteLease(clientId);

                    System.out.println(
                        "Lease expired: " + clientId + " -> " + ip
                    );
                }

                iterator.remove();
            }
        }
    }

    // Allocate an IP address

    public synchronized String offerAddress(String clientId) {

        removeExpiredLeases();

        if (activeLeases.containsKey(clientId)) {
            return activeLeases.get(clientId);
        }

        if (offeredIPs.containsKey(clientId)) {
            return offeredIPs.get(clientId);
        }

        String ip = availableIPs.poll();

        if (ip == null) {
            return null;
        }

        offeredIPs.put(clientId, ip);

        return ip;
    }

    // Confirm allocation and save lease

    public synchronized String confirmLease(String clientId) {

        removeExpiredLeases();

        if (activeLeases.containsKey(clientId)) {
            return activeLeases.get(clientId);
        }

        String ip = offeredIPs.remove(clientId);

        if (ip == null) {
            return null;
        }

        long expiry = System.currentTimeMillis() + LEASE_DURATION_MS;

        activeLeases.put(clientId, ip);
        leaseExpiry.put(clientId, expiry);

        database.saveLease(clientId, ip, expiry);

        return ip;
    }

    // Validate requested IP

    public synchronized boolean isValidOffer(
        String clientId, String requestedIP
    ) {

        removeExpiredLeases();

        String offeredIP = offeredIPs.get(clientId);

        if (offeredIP != null && offeredIP.equals(requestedIP)) {
            return true;
        }

        String activeIP = activeLeases.get(clientId);

        return activeIP != null && activeIP.equals(requestedIP);
    }

    // Renew lease

    public synchronized boolean renewLease(String clientId) {

        removeExpiredLeases();

        if (!activeLeases.containsKey(clientId)) {
            return false;
        }

        long expiry = System.currentTimeMillis() + LEASE_DURATION_MS;

        leaseExpiry.put(clientId, expiry);

        database.saveLease(
            clientId,
            activeLeases.get(clientId),
            expiry
        );

        return true;
    }

    // Get remaining lease time

    public synchronized long getRemainingLeaseSeconds(String clientId) {

        removeExpiredLeases();

        Long expiry = leaseExpiry.get(clientId);

        if (expiry == null) {
            return 0;
        }

        return Math.max(
            0,
            (expiry - System.currentTimeMillis()) / 1000
        );
    }

    // Background expiration scheduler calls this

    public synchronized void expireLeases() {
        removeExpiredLeases();
    }

    // Release IP address

    public synchronized void releaseLease(String clientId) {

        removeExpiredLeases();

        String ip = activeLeases.remove(clientId);

        leaseExpiry.remove(clientId);

        if (ip == null) {
            ip = offeredIPs.remove(clientId);
        }

        if (ip != null) {

            availableIPs.add(ip);

            database.deleteLease(clientId);
        }
    }


    // Return IP pool statistics as JSON

    public synchronized String getStatusJson() {

        removeExpiredLeases();

        return "{"
            + "\"availableIPs\":" + availableIPs.size() + ","
            + "\"offeredIPs\":" + offeredIPs.size() + ","
            + "\"activeLeases\":" + activeLeases.size()
            + "}";
    }

    // Return active leases as JSON

    public synchronized String getLeasesJson() {

        removeExpiredLeases();

        StringBuilder json = new StringBuilder("[");

        boolean first = true;

        for (String clientId : activeLeases.keySet()) {

            if (!first) {
                json.append(",");
            }

            String ip = activeLeases.get(clientId);

            long remaining = getRemainingLeaseSeconds(clientId);

            json.append("{")
                .append("\"clientId\":\"").append(clientId).append("\",")
                .append("\"ipAddress\":\"").append(ip).append("\",")
                .append("\"remainingSeconds\":").append(remaining)
                .append("}");

            first = false;
        }

        json.append("]");

        return json.toString();
    }

    // Display pool status

    public synchronized void displayStatus() {

        removeExpiredLeases();

        System.out.println("\n--- IP POOL STATUS ---");

        System.out.println("Available IPs: " + availableIPs.size());

        System.out.println("Offered IPs: " + offeredIPs.size());

        System.out.println("Active Leases: " + activeLeases.size());

        for (String clientId : activeLeases.keySet()) {

            System.out.println(
                clientId + " -> " + activeLeases.get(clientId)
                + " | Remaining: "
                + getRemainingLeaseSeconds(clientId) + " seconds"
            );
        }

        System.out.println("----------------------\n");
    }
}
