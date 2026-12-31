package com.lancelarsen.xrhelper;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.net.*;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.net.Inet4Address;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    DashboardLayout board;
    TextView stateText, ipText, copyButton, clock, battery, charging, thermal, temperature, storage, memory, usb, all;
    String addresses = "";
    private AdbDiscovery discovery;
    private boolean showDeveloperSetup;
    private DebugState developerState = DebugState.UNKNOWN;
    boolean myApps = true;
    boolean appsLoaded;
    List<AppCatalog.Entry> apps = List.of();
    final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService loader = Executors.newSingleThreadExecutor();
    private int loadGeneration;
    private final Runnable tick = new Runnable() { public void run() { refresh(); handler.postDelayed(this,2000); } };

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        createDashboard();
    }
    void createDashboard() {
        showDeveloperSetup=false;
        board = new DashboardLayout(this);setContentView(board);
        board.setOnApplyWindowInsetsListener((view,insets)-> {
            var bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            view.setPadding(bars.left,bars.top,bars.right,bars.bottom);return insets;
        });
        ImageView logo=board.icon("logo",R.drawable.wordmark);logo.setContentDescription("Android XR Helper");logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        // Trim transparent asset padding in the drawable, preserving the supplied/generated typography.
        Bitmap source=BitmapFactory.decodeResource(getResources(),R.drawable.wordmark);
        Rect bounds=alphaBounds(source);
        if(bounds.width()>0)logo.setImageBitmap(Bitmap.createBitmap(source,bounds.left,bounds.top,bounds.width(),bounds.height()));
        board.icon("android",R.drawable.word_android);
        board.button("quick","Quick Settings",false,R.drawable.ic_gear,v->quickSettings());
        board.debuggingTarget("usbTarget",v->usbSettings());
        board.debuggingTarget("wifiTarget",v->wireless());
        board.text("usbTitle","USB Debugging",25,DashboardLayout.WHITE,true);
        board.text("usbState","",26,DashboardLayout.CYAN,true);
        usb=board.text("usb","Checking",32,DashboardLayout.WHITE,true);
        board.button("pair","Pair & Connect",true,R.drawable.ic_link,v->{if(showDeveloperSetup) enableDeveloper(); else pair();}).setBackground(DashboardLayout.panel(0xfff8edff,0xffbb98ff,80));
        board.text("by","Created by",24,DashboardLayout.WHITE,false).setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        board.text("credit","Lance Larsen",24,DashboardLayout.CYAN,false).setOnClickListener(v->link("https://lancelarsen.com"));
        board.text("bar","|",24,DashboardLayout.WHITE,false);
        board.text("repo","GitHub Repo",24,DashboardLayout.CYAN,false).setOnClickListener(v->link("https://github.com/lancelarsen/AndroidXRHelper"));
        clock=board.text("clock","",26,DashboardLayout.WHITE,false);clock.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
        board.icon("wifi",R.drawable.ic_wifi);board.icon("network",R.drawable.ic_network);
        board.text("debugTitle","Wireless Debugging",25,DashboardLayout.WHITE,true);
        stateText=board.text("state","Checking",26,DashboardLayout.CYAN,true);
        stateText.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ipText=board.text("ip","Checking",36,DashboardLayout.WHITE,true);ipText.setMaxLines(2);
        copyButton=board.button("copy","",false,R.drawable.ic_copy,v->copyIp());
        board.button("mine","My Apps",true,R.drawable.ic_apps,v->setFilter(true));
        copyButton.setContentDescription("Copy IP and Port");
        all=board.button("all","All Apps",false,R.drawable.ic_layers,v->setFilter(false));
        View health=new View(this);health.setContentDescription("Device Info");board.add("healthPanel",health);
        // Panel must be below its labels; later children draw over it.
        board.icon("memoryIcon",R.drawable.ic_memory);
        board.text("memoryLabel","Available RAM",25,DashboardLayout.WHITE,true);
        memory=board.text("memory","Unknown",35,DashboardLayout.WHITE,true);
        health.setOnClickListener(v->deviceInfo());
        board.icon("batteryIcon",R.drawable.ic_battery);board.text("batteryLabel","Battery",25,DashboardLayout.WHITE,true);
        battery=board.text("battery","--",40,DashboardLayout.WHITE,true);charging=board.text("charging","Unknown",24,DashboardLayout.CYAN,false);
        board.icon("thermalIcon",R.drawable.ic_thermal);board.text("thermalLabel","Thermal",25,DashboardLayout.WHITE,true);
        thermal=board.text("thermal","Unknown",36,DashboardLayout.CYAN,true);
        for(String key:new String[]{"thermal","storage","memory"}) {
            TextView detail=board.text(key+"Detail","—",23,DashboardLayout.WHITE,true);
            detail.setMaxLines(1);
            detail.setGravity(Gravity.CENTER);
        }
        temperature=(TextView)board.views.get("thermalDetail");
        board.icon("storageIcon",R.drawable.ic_storage);board.text("storageLabel","Storage",25,DashboardLayout.WHITE,true);
        storage=board.text("storage","Unknown",35,DashboardLayout.WHITE,true);
        myApps=getSharedPreferences("view",MODE_PRIVATE).getBoolean("myApps",true);setFilter(myApps);
    }
    static Rect alphaBounds(Bitmap bitmap) {
        int left=bitmap.getWidth(),top=bitmap.getHeight(),right=0,bottom=0;
        int[] row=new int[bitmap.getWidth()];
        for(int y=0;y<bitmap.getHeight();y++){bitmap.getPixels(row,0,row.length,0,y,row.length,1);
            for(int x=0;x<row.length;x++)if(Color.alpha(row[x])>180){left=Math.min(left,x);right=Math.max(right,x+1);top=Math.min(top,y);bottom=Math.max(bottom,y+1);}}
        return new Rect(left,top,right,bottom);
    }
    private final BroadcastReceiver changes = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) { loadApps(); }
    };
    @Override protected void onStart(){
        super.onStart();
        IntentFilter filter=new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        filter.addAction(Intent.ACTION_PACKAGE_REMOVED);
        filter.addAction(Intent.ACTION_PACKAGE_REPLACED);
        filter.addDataScheme("package");
        registerReceiver(changes,filter);
    }
    @Override protected void onStop(){unregisterReceiver(changes);super.onStop();}
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(tick);tick.run();loadApps();}
    @Override protected void onPause(){handler.removeCallbacks(tick);stopDiscovery();super.onPause();}
    @Override protected void onDestroy(){loadGeneration++;loader.shutdownNow();super.onDestroy();}
    void loadApps(){int generation=++loadGeneration;loader.execute(()->{
        List<AppCatalog.Entry> found=AppCatalog.load(this);
        handler.post(()->{if(!isDestroyed()&&generation==loadGeneration){apps=found;appsLoaded=true;renderApps();}});
    });}
    void setFilter(boolean value){myApps=value;getSharedPreferences("view",MODE_PRIVATE).edit().putBoolean("myApps",value).apply();
        board.selectTab((TextView)board.views.get("mine"),value);
        board.selectTab(all,!value);
        board.scroll.scrollTo(0,0);
        renderApps();}
    void renderApps(){board.grid.removeAllViews();
        for(AppCatalog.Entry app:apps){if(myApps&&!app.mine())continue;
            ImageView icon=new ImageView(this);icon.setImageDrawable(app.icon());icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            icon.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x558affff),null,new ColorDrawable(Color.WHITE)));icon.setContentDescription(app.label());
            icon.setTooltipText(app.label()+" · Hold for Details");icon.setFocusable(true);icon.setClickable(true);
            icon.setTag(app.packageName());icon.setOnClickListener(v->launch(app));icon.setOnLongClickListener(v->{details(app);return true;});
            icon.setOnFocusChangeListener((v,focused)->{v.setAlpha(focused?0.82f:1f);});
            LinearLayout tile=new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setTag(app.packageName());
            tile.addView(icon,new LinearLayout.LayoutParams(-1,0,1));
            TextView label=new TextView(this);
            label.setShadowLayer(6,0,2,Color.BLACK);label.setText(app.label());label.setGravity(Gravity.CENTER);
            label.setTextColor(DashboardLayout.WHITE);label.setMaxLines(1);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setTypeface(getResources().getFont(R.font.outfit));
            label.setFontVariationSettings("'wght' 500");
            tile.addView(label);
            label.setOnClickListener(v->icon.performClick());
            board.grid.addView(tile);
        }
        if(board.grid.getChildCount()==0){TextView empty=new TextView(this);empty.setText(!appsLoaded?"Loading Apps":myApps?"No My Apps Yet\nOpen All Apps and hold an icon to add it.":"No Launcher Apps Found");empty.setTextColor(DashboardLayout.WHITE);empty.setTextSize(17);board.grid.addView(empty);}
        board.requestLayout();
    }
    void launch(AppCatalog.Entry app){if(!tryOpen(app.launch())){Toast.makeText(this,"This app is no longer available.",Toast.LENGTH_LONG).show();loadApps();}}
    DashboardDialog details(AppCatalog.Entry app){
        String updated=DateFormat.getDateTimeInstance(DateFormat.MEDIUM,DateFormat.SHORT).format(new Date(app.updated()));
        return new DashboardDialog(this,app.label()).icon(app.icon())
            .message("Version "+app.version()+"\nBuild "+app.build()+"\nUpdated "+updated+"\nInstall Source: "+app.source()+"\n\n"+app.packageName())
            .action("Launch",()->launch(app))
            .action(app.mine()?"Remove from My Apps":"Add to My Apps",()->{
                getSharedPreferences("projects",MODE_PRIVATE).edit().putBoolean(app.packageName(),!app.mine()).apply();loadApps();})
            .present();
    }
    private void stopDiscovery() {
        if (discovery != null) discovery.stop();
        discovery = null;
    }
    void copyIp(){if(addresses.isEmpty())return;getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Wi-Fi Address",addresses));Toast.makeText(this,"Address copied",Toast.LENGTH_SHORT).show();}
    void refresh(){
        DebugState state;
        try{state=DebugState.fromSetting(Settings.Global.getString(getContentResolver(),"adb_wifi_enabled"));}
        catch(SecurityException|IllegalArgumentException e){state=DebugState.UNKNOWN;}
        renderDebugState(state);
        Set<String> ipv4 = new LinkedHashSet<>();
        Set<String> ipv6 = new LinkedHashSet<>();
        boolean wifi = false;
        boolean unavailable = false;
        try {
            ConnectivityManager cm = getSystemService(ConnectivityManager.class);
            // Inspect Wi-Fi networks specifically, rather than accidentally displaying a VPN address.
            for (Network n : cm.getAllNetworks()) {
                NetworkCapabilities caps = cm.getNetworkCapabilities(n);
                if (caps == null || !caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                        || caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue;
                wifi = true;
                LinkProperties props = cm.getLinkProperties(n);
                if (props == null) continue;
                for (LinkAddress link : props.getLinkAddresses()) {
                    var address = link.getAddress();
                    if (address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isAnyLocalAddress()) continue;
                    if (address instanceof Inet4Address) ipv4.add(address.getHostAddress());
                    else ipv6.add(address.getHostAddress());
                }
            }
        } catch (SecurityException e) { unavailable = true; }
        List<String> display = new ArrayList<>(ipv4);
        display.addAll(ipv6);
        if (state == DebugState.OFF || display.isEmpty()) {
            stopDiscovery();
        } else if (discovery == null) {
            discovery = new AdbDiscovery(getSystemService(android.net.nsd.NsdManager.class));
            discovery.start();
        }
        endpoint = discovery == null ? "" : discovery.endpoint(display);
        addresses = endpoint.isEmpty() ? String.join("\n", display) : endpoint;

        ipText.setMaxLines(!endpoint.isEmpty() && !endpoint.startsWith("[") ? 1 : 2);
        ipText.setText(!addresses.isEmpty() ? addresses : unavailable ? "Unavailable" : wifi ? "Waiting for IP" : "Not Connected");
        if (setupDialog != null) updateSetup();
        copyButton.setEnabled(!addresses.isEmpty());
        copyButton.setAlpha(addresses.isEmpty() ? 0.45f : 1f);
        ipText.setContentDescription("Wi-Fi address: " + ipText.getText());

        Date now=new Date();
        String date=new SimpleDateFormat("MMM d, yyyy",Locale.getDefault()).format(now);
        String time=android.text.format.DateFormat.getTimeFormat(this).format(now);
        clock.setText(date+(board.narrow?"\n":"    ")+time);
        Intent status=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
        ActivityManager.MemoryInfo ram=new ActivityManager.MemoryInfo();
        getSystemService(ActivityManager.class).getMemoryInfo(ram);
        board.gauge("memory",ram.availMem,ram.totalMem,ram.lowMemory?GaugeScale.RED:0xffbd93ff);
        setTotal("memory",ram.totalMem);
        memory.setText(String.format(Locale.getDefault(),"%.1f GB",ram.availMem/1e9));
        String debug="Unknown";
        try {
            DebugState enabled=DebugState.fromSetting(Settings.Global.getString(getContentResolver(),"adb_enabled"));
            debug=enabled==DebugState.ON?"On":enabled==DebugState.OFF?"Off":"Unknown";
        } catch(SecurityException ignored){}
        Intent cable=registerReceiver(null,new IntentFilter("android.hardware.usb.action.USB_STATE"));
        String data=cable==null||!cable.hasExtra("connected")?"Status Unknown":
                !cable.getBooleanExtra("connected",false)?"Disconnected":
                !cable.getBooleanExtra("configured",false)?"USB Unconfigured":
                cable.getBooleanExtra("adb",false)?"ADB Configured":"Data Connected";
        try {
            developerState=DebugState.fromSetting(Settings.Global.getString(
                    getContentResolver(), Settings.Global.DEVELOPMENT_SETTINGS_ENABLED));
        } catch(SecurityException | IllegalArgumentException unavailableSetting) {
            developerState=DebugState.UNKNOWN;
        }
        renderConnectionAction(DebugState.offerSetup(developerState,state,
                debug.equals("On") || (cable!=null && cable.getBooleanExtra("adb",false)), !endpoint.isEmpty()));
        TextView usbState=(TextView)board.views.get("usbState");
        if(cable!=null && cable.getBooleanExtra("adb",false)) debug="On";
        usbState.setText(debug.equals("Off")?"Off · Enable":debug);
        board.badge(usbState,debug.equals("On"));
        usb.setText(data);
        board.views.get("usbTarget").setContentDescription("USB debugging "+debug+", "+data+". Open USB debugging settings.");
        int level=status==null?-1:status.getIntExtra(BatteryManager.EXTRA_LEVEL,-1);
        int max=status==null?-1:status.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
        board.gauge("battery",level,max,GaugeScale.remainingColor(level,max));
        battery.setText(level>=0&&max>0?Math.round(level*100f/max)+"%":"Unknown");
        int chargingState=status==null?-1:status.getIntExtra(BatteryManager.EXTRA_STATUS,-1);
        renderCharging(chargingState);
        temperature.setText(batteryTemperature(status));
        temperature.setContentDescription("Battery temperature "+temperature.getText());
        int severity=-1;
        try { severity=getSystemService(PowerManager.class).getCurrentThermalStatus(); }
        catch(SecurityException ignored) {}
        int tenths=status==null?Integer.MIN_VALUE:status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
        renderThermal(tenths,severity);
        ((TextView)board.views.get("storageLabel")).setText(board.narrow?"Free Space":"Free Storage");
        try{StatFs disk=new StatFs(Environment.getDataDirectory().getPath());
            long available=disk.getAvailableBytes();
            board.gauge("storage",available,disk.getTotalBytes(),GaugeScale.remainingColor(available,disk.getTotalBytes()));
            setTotal("storage",disk.getTotalBytes());
            storage.setText(String.format(Locale.getDefault(),"%.0f GB",available/1_000_000_000d));}
        catch(IllegalArgumentException e){board.gauge("storage",0,0,GaugeScale.UNKNOWN);setTotal("storage",0);storage.setText("Unknown");}
    }
    private String endpoint="";
    private DebugState wirelessState;
    void renderDebugState(DebugState state) {
        wirelessState=state;
        stateText.setText(state==DebugState.ON?"On":state==DebugState.OFF?"Off · Enable":"Unknown");
        board.badge(stateText,state==DebugState.ON);
        board.views.get("wifiTarget").setContentDescription("Wireless debugging "+stateText.getText()+". Open wireless debugging settings.");
    }

    private void usbSettings() {
        if (showDeveloperSetup) { developerOptions(); return; }
        Intent intent=new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                .putExtra(":settings:fragment_args_key","enable_adb");
        if (tryOpen(intent)) Toast.makeText(this,"Select USB debugging in Developer options.",Toast.LENGTH_LONG).show();
        else developerGuide(false);
    }

    private void link(String url) {
        if(!tryOpen(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url))))
            Toast.makeText(this,"No browser available.",Toast.LENGTH_SHORT).show();
    }
    private void wireless() {
        if(showDeveloperSetup) { developerOptions(); return; }
        if(wirelessState!=DebugState.OFF || checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS)!=android.content.pm.PackageManager.PERMISSION_GRANTED) {
            openDebugging();
            return;
        }
        new DashboardDialog(this,"Enable Wireless Debugging?")
            .message("Use only on a trusted network. Android may ask you to approve this Wi-Fi network.")
            .action("Enable",()->{
                try {
                    if(Settings.Global.putInt(getContentResolver(),"adb_wifi_enabled",1)) {
                        handler.postDelayed(()->{
                            if(hasWindowFocus() && wirelessState!=DebugState.ON) openDebugging();
                        },3000);
                        return;
                    }
                } catch(SecurityException ignored){}
                openDebugging();
            }).present();
    }
    void renderConnectionAction(boolean setup) {
        TextView action=(TextView)board.views.get("pair");
        if (setup==showDeveloperSetup) return;
        showDeveloperSetup=setup;
        action.setTag(setup?R.drawable.ic_gear:R.drawable.ic_link);
        action.setText(setup?"Enable Developer":"Pair & Connect");
        board.requestLayout();
    }

    private void openBuildNumber() {
        // AOSP Settings can highlight a preference. Other builds may only open About device.
        String key=":settings:fragment_args_key";
        Bundle args=new Bundle();
        args.putString(key,"build_number");
        Intent about=new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)
                .putExtra(key,"build_number").putExtra(":settings:show_fragment_args",args);
        if (!tryOpen(about)) openSettings(new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS));
        Toast.makeText(this,"In About device, tap Build number seven times.",Toast.LENGTH_LONG).show();
    }

    DashboardDialog enableDeveloper() {
        return new DashboardDialog(this,"Enable Developer Options")
            .message("In About device, scroll to Build number and tap it seven times. Enter your PIN if asked.\n\nReturn here to pair, or open Developer options to turn on USB or wireless debugging.")
            .action("Open About Device",this::openBuildNumber)
            .action("Open Developer Options",this::openDeveloperShortcut)
            .action("Pair & Connect",this::pair)
            .present();
    }

    private DashboardDialog setupDialog;
    private String lastSetup;

    DashboardDialog pair() {
        DashboardDialog dialog = new DashboardDialog(this, "Pair & Connect");
        setupDialog = dialog;
        lastSetup = null;
        dialog.setOnDismissListener(d -> {
            if (setupDialog == dialog) setupDialog = null;
        });
        refresh();
        return dialog.present();
    }

    private void updateSetup() {
        String ip = addresses.isEmpty() ? ipText.getText().toString() : addresses.split("\n")[0];
        String state = wirelessState == DebugState.ON ? "On" : wirelessState == DebugState.OFF ? "Off" : "Unknown";
        String summary = "Wireless Debugging    " + state + "\n"
                + (endpoint.isEmpty() ? "Wi-Fi    " + ip : "Connect Address    " + endpoint);
        if (summary.equals(lastSetup)) return;
        lastSetup = summary;
        DashboardDialog dialog = setupDialog;
        dialog.resetSteps();
        dialog.status(summary);
        if (addresses.isEmpty()) {
            dialog.section("Check Wi-Fi")
                .message("Connect the headset and computer to the same Wi-Fi network. XR Helper will check again automatically.")
                .action("Open Wi-Fi Settings", () -> openSettings(new Intent(Settings.ACTION_WIFI_SETTINGS)));
            return;
        }
        if (wirelessState == DebugState.OFF) {
            dialog.section("Enable Wireless Debugging")
                .message("Turn on wireless debugging and approve this network if asked. Then return to XR Helper.")
                .action("Enable Wireless Debugging", this::wireless);
            return;
        }
        if (wirelessState == DebugState.UNKNOWN && endpoint.isEmpty()) {
            dialog.message("Check that Wireless debugging is on in Developer options.");
        }
        dialog.section("Already Connected?")
            .message("On the same Wi-Fi, run this in a computer terminal.")
            .command("adb devices -l")
            .message("If this headset's wireless entry shows \"device\", you're connected. You can close this window.")
            .section("Previously Paired");
        if (endpoint.isEmpty()) {
            dialog.message("Looking for the connection port. You can also use IP address & port on the main Wireless debugging screen.")
                .command("adb connect IP:PORT");
        } else {
            String command = "adb connect " + endpoint;
            dialog.command(command).action("Copy Command on Headset", () -> {
                getSystemService(ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("ADB", command));
                Toast.makeText(this,"Command copied",Toast.LENGTH_SHORT).show();
            });
        }
        dialog.message("Run the connect command on your computer, then check adb devices -l again.")
            .section("New Computer")
            .message("Check Paired devices in Wireless debugging. Pair once if your computer is missing.")
            .action("Pair a New Computer", this::pairComputer)
            .action("Open Wireless Debugging", this::openDebugging);
    }

    DashboardDialog pairComputer() {
        return new DashboardDialog(this,"Pair a New Computer")
            .section("1   On the Headset")
            .message("In Wireless debugging, select Pair device with pairing code. Keep that screen open.")
            .action("Open Wireless Debugging",this::openDebugging)
            .section("2   On the Computer")
            .message("In a terminal, replace IP:PAIR_PORT with the address and temporary port beside the six-digit code.")
            .command("adb pair IP:PAIR_PORT")
            .message("Enter the code when prompted.")
            .section("3   After Pairing")
            .message("Check the connection. If the headset is missing, use the main Wireless debugging screen's connection port.")
            .action("Check Connection",this::pair).present();
    }

    DashboardDialog quickSettings() {
        return new DashboardDialog(this,"Quick Settings")
            .action("Wireless Debugging",this::wireless)
            .action("Developer Options",this::developerOptions)
            .action("Wi-Fi",()->openSettings(new Intent(Settings.ACTION_WIFI_SETTINGS)))
            .action("Bluetooth",()->openSettings(new Intent(Settings.ACTION_BLUETOOTH_SETTINGS)))
            .action("Applications",()->openSettings(new Intent(Settings.ACTION_APPLICATION_SETTINGS)))
            .action("XR Capabilities",this::deviceInfo)
            .action("System Settings",()->openSettings(new Intent(Settings.ACTION_SETTINGS)))
            .present();
    }

    void developerOptions() {
        // Android masks DEVELOPMENT_SETTINGS_ENABLED for third-party apps.
        if ((developerState == DebugState.ON || wirelessState == DebugState.ON) && tryOpen(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))) return;
        developerGuide(true);
    }

    private void openDeveloperShortcut() {
        if (!tryOpen(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS))) developerGuide(false);
    }

    DashboardDialog developerGuide(boolean offerShortcut) {
        DashboardDialog guide = new DashboardDialog(this,"Developer Options")
            .message("If you see the Developer options switch, turn it on. If the menu is hidden, open About device and tap Build number seven times. Enter your PIN if prompted.\n\nThen open Settings > System > Developer options and turn on USB or wireless debugging.");
        if (offerShortcut) guide.action("Open Developer Options",this::openDeveloperShortcut);
        return guide.action("Open About Device",this::openBuildNumber)
            .present();
    }

    void setTotal(String key,long bytes) {
        TextView detail=(TextView)board.views.get(key+"Detail");
        String value=bytes<=0?"—":String.format(Locale.getDefault(),key.equals("memory")?"%.1f GB":"%.0f GB",bytes/1e9);
        detail.setText(bytes>0?"of "+value:value);
        detail.setContentDescription((key.equals("memory")?"Total RAM ":"Total storage ")+value);
    }

    void renderThermal(int tenths,int severity) {
        String[] names={"Normal","Light","Moderate","Severe","Critical","Emergency","Shutdown"};
        int color=GaugeScale.thermalColor(severity);
        // 0–60 °C is a visual range, not a device-specific warning threshold.
        board.gauge("thermal",tenths,600,color);
        thermal.setText(severity>=0 && severity<names.length?names[severity]:"Unknown");
        thermal.setTextColor(color);
    }

    void renderCharging(int status) {
        board.views.get("batteryIcon").setActivated(status == BatteryManager.BATTERY_STATUS_CHARGING);
        charging.setText(switch (status) {
            case BatteryManager.BATTERY_STATUS_CHARGING -> "Charging";
            case BatteryManager.BATTERY_STATUS_FULL -> "Full";
            case BatteryManager.BATTERY_STATUS_DISCHARGING -> "On Battery";
            case BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not Charging";
            default -> "Unknown";
        });
    }

    static String batteryTemperature(Intent status) {
        if (status==null || !status.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) return "—";
        int tenths=status.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,Integer.MIN_VALUE);
        return tenths==Integer.MIN_VALUE ? "—" : String.format(Locale.getDefault(),"%.1f°C",tenths/10f);
    }

    private void deviceInfo() {
        String temp=batteryTemperature(registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED)));
        String signal="Unknown";
        try {
            var wifi=getApplicationContext().getSystemService(android.net.wifi.WifiManager.class);
            var connection=wifi==null?null:wifi.getConnectionInfo();
            if(connection!=null){
                int rssi=connection.getRssi();
                if(rssi>-127 && rssi<0) signal=(rssi>=-55?"Excellent":rssi>=-67?"Good":rssi>=-75?"Fair":"Weak")+" ("+rssi+" dBm)";
            }
        } catch(SecurityException ignored){}
        long minutes=SystemClock.elapsedRealtime()/60000;
        List<String> features=new ArrayList<>();
        for(var feature:getPackageManager().getSystemAvailableFeatures()){
            String name=feature.name;
            if(name!=null && name.contains(".xr."))
                features.add(name.replace("android.software.xr.api.","").replace("android.hardware.xr.input.","")
                    .replace("hand_tracking","Hand Tracking").replace("openxr","OpenXR").replace("spatial","Spatial")+
                    (feature.version>0?" (feature "+feature.version+")":""));
        }
        Collections.sort(features);
        String body=Build.MANUFACTURER+" "+Build.MODEL+"\nAndroid "+Build.VERSION.RELEASE+" · API "+Build.VERSION.SDK_INT+
            "\nUptime   "+minutes/60+"h "+minutes%60+"m\nBattery   "+battery.getText()+" · "+charging.getText()+
            "\nBattery Temperature   "+temp+"\nThermal   "+thermal.getText()+"\nFree Storage   " +storage.getText()+" "+((TextView)board.views.get("storageDetail")).getText()+
            "\nAvailable Memory   "+memory.getText()+" "+((TextView)board.views.get("memoryDetail")).getText()+"\nWi-Fi Signal   "+signal+"\n\nXR Capabilities\n"+
            (features.isEmpty()?"No XR features reported":String.join("\n",features))+
            "\n\nAndroid reports these features. App permissions and runtime support can vary.";
        new DashboardDialog(this,"Device Info").message(body)
            .action("Copy Diagnostics",()->getSystemService(ClipboardManager.class)
                .setPrimaryClip(ClipData.newPlainText("Device Info",body))).present();
    }
    void openDebugging() {

        // Supported on some Android builds; failures fall through to the public Developer Options action.

        Intent direct = new Intent().setClassName("com.android.settings", "com.android.settings.Settings$WirelessDebuggingActivity");

        if (tryOpen(direct)) return;

        Bundle args = new Bundle();

        args.putString(":settings:fragment_args_key", "toggle_adb_wireless");

        Intent developer = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)

                .putExtra(":settings:show_fragment_args", args)

                .putExtra(":settings:fragment_args_key", "toggle_adb_wireless");

        if (tryOpen(developer)) {

            Toast.makeText(this, "Select Wireless debugging, then Use wireless debugging.", Toast.LENGTH_LONG).show();

            return;

        }

        developerGuide(false);

    }



    private boolean tryOpen(Intent intent) {

        try { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return true; }

        catch (ActivityNotFoundException | SecurityException e) { return false; }

    }

    private void openSettings(Intent intent) {

        if (!tryOpen(intent) && !tryOpen(new Intent(Settings.ACTION_SETTINGS)))

            Toast.makeText(this, "Settings could not be opened on this headset.", Toast.LENGTH_LONG).show();

    }

}
