package com.lancelarsen.xrhelper;

import android.annotation.TargetApi;
import android.net.nsd.NsdManager;
import android.net.nsd.NsdServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import java.net.InetAddress;
import java.util.*;

final class AdbDiscovery implements NsdManager.DiscoveryListener {
    private final NsdManager manager;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Map<String, NsdServiceInfo> services = new LinkedHashMap<>();
    private final Queue<NsdServiceInfo> pending = new ArrayDeque<>();
    private final Map<String, Runnable> subscriptions = new HashMap<>();
    private boolean resolving;
    private boolean active;

    AdbDiscovery(NsdManager manager) { this.manager = manager; }

    void start() {
        try {
            active = true;
            manager.discoverServices("_adb-tls-connect._tcp", NsdManager.PROTOCOL_DNS_SD, this);
        } catch (SecurityException | IllegalArgumentException e) { active = false; }
    }

    void stop() {
        checks.shutdownNow();
        if (!active) return;
        active = false;
        subscriptions.values().forEach(Runnable::run);
        subscriptions.clear();
        try { manager.stopServiceDiscovery(this); }
        catch (IllegalArgumentException | SecurityException ignored) {}
    }

    private final java.util.concurrent.ExecutorService checks =
            java.util.concurrent.Executors.newSingleThreadExecutor();
    private List<java.net.InetSocketAddress> advertised = List.of();
    private String verified = "";
    private boolean checking;
    private long retryAt;

    String endpoint(List<String> local) {
        if (!active) return "";
        List<java.net.InetSocketAddress> candidates = new ArrayList<>();
        for (String ip : local) {
            for (NsdServiceInfo info : services.values()) {
                if (info == null || info.getPort() <= 0) continue;
                List<InetAddress> hosts = Build.VERSION.SDK_INT >= 34
                        ? info.getHostAddresses() : Collections.singletonList(info.getHost());
                for (InetAddress host : hosts) {
                    if (host != null && ip.equals(host.getHostAddress()))
                        candidates.add(new java.net.InetSocketAddress(host, info.getPort()));
                }
            }
        }
        if (!candidates.equals(advertised)) {
            advertised = candidates;
            verified = "";
            retryAt = 0;
        }
        if (!checking && !candidates.isEmpty() && android.os.SystemClock.elapsedRealtime() >= retryAt) {
            checking = true;
            checks.execute(() -> {
                String result = listeningEndpoint(candidates);
                main.post(() -> {
                    checking = false;
                    if (!active || !advertised.equals(candidates)) return;
                    verified = result;
                    retryAt = android.os.SystemClock.elapsedRealtime() + (result.isEmpty() ? 5000 : 60000);
                });
            });
        }
        return verified;
    }

    // Stale mDNS records can survive a port change. Only check this device's own advertised
    // connection ports. A listening socket does not establish pairing or PC authorization.
    private static String listeningEndpoint(List<java.net.InetSocketAddress> candidates) {
        for (java.net.InetSocketAddress address : candidates) {
            try (java.net.Socket socket = new java.net.Socket()) {
                if (java.net.NetworkInterface.getByInetAddress(address.getAddress()) == null) continue;
                socket.connect(address, 400);
                return AdbAddress.format(address.getAddress().getHostAddress(), address.getPort());
            } catch (java.io.IOException | SecurityException ignored) {
                // Try the next local advertisement.
            }
        }
        return "";
    }

    public void onServiceFound(NsdServiceInfo info) {
        main.post(() -> {
            if (!active) return;
            String name = info.getServiceName();
            if (services.containsKey(name)) return;
            services.put(name, null);
            if (Build.VERSION.SDK_INT >= 34 && subscribe(info)) return;
            pending.add(info);
            resolveNext();
        });
    }

    // Track changes to the port even if the service name stays the same.
    @TargetApi(34)
    private boolean subscribe(NsdServiceInfo request) {
        String name = request.getServiceName();
        NsdManager.ServiceInfoCallback callback = new NsdManager.ServiceInfoCallback() {
            public void onServiceUpdated(NsdServiceInfo info) { services.replace(name, info); }
            public void onServiceLost() { services.replace(name, null); }
            public void onServiceInfoCallbackUnregistered() {}
            public void onServiceInfoCallbackRegistrationFailed(int error) {
                if (active && subscriptions.remove(name) != null) {
                    pending.add(request);
                    resolveNext();
                }
            }
        };
        try {
            manager.registerServiceInfoCallback(request, main::post, callback);
            subscriptions.put(name, () -> {
                try { manager.unregisterServiceInfoCallback(callback); }
                catch (IllegalArgumentException | SecurityException ignored) {}
            });
            return true;
        } catch (IllegalArgumentException | SecurityException e) { return false; }
    }

    // Older Android versions allow one outstanding resolution at a time.
    private void resolveNext() {
        if (!active || resolving || pending.isEmpty()) return;
        NsdServiceInfo request = pending.remove();
        resolving = true;
        try {
            manager.resolveService(request, new NsdManager.ResolveListener() {
                public void onResolveFailed(NsdServiceInfo info, int error) { finish(null); }
                public void onServiceResolved(NsdServiceInfo info) { finish(info); }
                private void finish(NsdServiceInfo info) {
                    main.post(() -> {
                        services.replace(request.getServiceName(), info);
                        resolving = false;
                        resolveNext();
                    });
                }
            });
        } catch (IllegalArgumentException | SecurityException e) {
            resolving = false;
            main.post(this::resolveNext);
        }
    }

    public void onServiceLost(NsdServiceInfo info) {
        main.post(() -> {
            services.remove(info.getServiceName());
            Runnable unsubscribe = subscriptions.remove(info.getServiceName());
            if (unsubscribe != null) unsubscribe.run();
        });
    }
    public void onDiscoveryStarted(String type) {}
    public void onStartDiscoveryFailed(String type, int error) { main.post(() -> active = false); }
    public void onDiscoveryStopped(String type) { main.post(() -> active = false); }
    public void onStopDiscoveryFailed(String type, int error) {}
}
