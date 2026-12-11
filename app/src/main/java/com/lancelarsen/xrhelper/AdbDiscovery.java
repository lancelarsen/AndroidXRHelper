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
        if (!active) return;
        active = false;
        subscriptions.values().forEach(Runnable::run);
        subscriptions.clear();
        try { manager.stopServiceDiscovery(this); }
        catch (IllegalArgumentException | SecurityException ignored) {}
    }

    String endpoint(List<String> local) {
        if (!active) return "";
        for (String ip : local) {
            for (NsdServiceInfo info : services.values()) {
                if (info == null) continue;
                List<InetAddress> hosts = Build.VERSION.SDK_INT >= 34
                        ? info.getHostAddresses() : Collections.singletonList(info.getHost());
                for (InetAddress host : hosts) {
                    if (host != null && ip.equals(host.getHostAddress()))
                        return AdbAddress.format(ip, info.getPort());
                }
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
