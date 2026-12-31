package com.lancelarsen.xrhelper;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.concurrent.atomic.AtomicReference;

/** Real app UID instrumentation, including native-view captures at reference and narrow sizes. */
public class SmokeTest extends Instrumentation {
    private MainActivity app;
    private boolean developerCheck;
    private String expectedEndpoint;
    @Override public void onCreate(Bundle args){super.onCreate(args);developerCheck=Boolean.parseBoolean(args.getString("developerCheck"));expectedEndpoint=args.getString("endpoint");start();}
    private void ui(Runnable action){AtomicReference<Throwable> error=new AtomicReference<>();runOnMainSync(()->{try{action.run();}catch(Throwable e){error.set(e);}});if(error.get()!=null)throw new AssertionError(error.get());}
    @Override public void onStart(){Bundle result=new Bundle();
        try{
            app=(MainActivity)startActivitySync(new Intent(getTargetContext(),MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
            if (developerCheck) {
                ui(()->{
                    app.refresh();
                    result.putString("development",android.provider.Settings.Global.getString(
                            app.getContentResolver(),android.provider.Settings.Global.DEVELOPMENT_SETTINGS_ENABLED));
                    for(String key:new String[]{"memoryDetail","storageDetail","memory","storage","thermal","usbState"})
                        result.putString(key,((TextView)app.board.views.get(key)).getText().toString());
                    result.putString("batteryIcon",app.board.views.get("batteryIcon").isActivated()?"bolt":"plain");
                    result.putString("charging",app.charging.getText().toString());
                    result.putString("temperature",app.temperature.getText().toString());
                    result.putString("wireless",app.stateText.getText().toString());
                    result.putString("action",((TextView)app.board.views.get("pair")).getText().toString());
                });
                finish(Activity.RESULT_OK,result);
                return;
            }
            for(int i=0;i<50;i++){AtomicReference<Boolean> loaded=new AtomicReference<>(false);ui(()->loaded.set(!app.apps.isEmpty()));if(loaded.get())break;Thread.sleep(100);}
            if (expectedEndpoint != null) {
                for (int i=0; i<60; i++) {
                    AtomicReference<String> current = new AtomicReference<>();
                    ui(() -> {app.refresh(); current.set(app.addresses);});
                    if (expectedEndpoint.equals(current.get())) break;
                    Thread.sleep(150);
                }
            }
            captureSetup(false);
            captureSetup(true);
            verifyFavoriteDialog();
            if (expectedEndpoint != null) {
                for (int i=0; i<100; i++) {
                    AtomicReference<String> shown=new AtomicReference<>();
                    ui(()->shown.set(app.ipText.getText().toString()));
                    if(expectedEndpoint.equals(shown.get())) break;
                    Thread.sleep(100);
                }
            }
            ui(()->{
                require(!app.apps.isEmpty(),"Catalog failed to load");app.refresh();
                require(app.addresses.length()>0,"No Wi-Fi IP on connected test device");
                require(!app.clock.getText().toString().isEmpty(),"Clock missing");
                require(!app.battery.getText().toString().equals("--"),"Battery not refreshed");
                app.renderDebugState(DebugState.OFF);require(app.stateText.getText().toString().equals("Off · Enable"),"Off state");
                app.renderDebugState(DebugState.UNKNOWN);require(app.stateText.getText().toString().equals("Unknown"),"Unknown state");app.refresh();
                app.setFilter(true);int myCount=app.board.grid.getChildCount();
                require(myCount>=1,"No project icons");
                for(int i=0;i<myCount;i++){
                    LinearLayout tile=(LinearLayout)app.board.grid.getChildAt(i);View view=tile.getChildAt(0);
                    require(view.getContentDescription()!=null,"Missing accessible app name");
                    String pkg=(String)view.getTag();
                    var entry=app.apps.stream().filter(a->a.packageName().equals(pkg)).findFirst().orElseThrow();
                    require(((ImageView)view).getDrawable()==entry.icon(),"App icon was substituted");
                }
                app.setFilter(false);require(app.board.grid.getChildCount()>myCount,"All Apps filter did not expand");
            });
            capture("all-apps.png",1586,992);
            capture("all-apps-narrow.png",600,1100);
            ui(()->{
                app.board.scroll.scrollTo(0,app.board.grid.getMeasuredHeight());
                require(app.board.scroll.getScrollY()>0,"All Apps is not scrollable");
                app.setFilter(true);app.board.scroll.scrollTo(0,0);app.copyIp();
                if(expectedEndpoint!=null) require(expectedEndpoint.equals(app.addresses),"Wrong connection address");
                ClipData clip=app.getSystemService(ClipboardManager.class).getPrimaryClip();
                require(clip!=null&&clip.getItemAt(0).getText().toString().equals(app.addresses),"Copy IP failed");
            });
            capture("reference-size.png",1586,992);
            capture("narrow.png",600,1100);
            capture("dashboard.png",1586,992);
            capture("compact.png",600,1100);
            result.putString("stream","PASS: app UID status/IP/health/clock, Off/Unknown, real launcher icons, filters, clipboard, wide/narrow layout and captures");
            ui(()->app.finish());finish(Activity.RESULT_OK,result);
        }catch(Throwable e){result.putString("stream","FAIL: "+e);if(app!=null)ui(()->app.finish());finish(Activity.RESULT_CANCELED,result);}
    }
    private void captureSetup(boolean pairing) {
        AtomicReference<DashboardDialog> dialog = new AtomicReference<>();
        ui(() -> dialog.set(pairing ? app.pairComputer() : app.pair()));
        waitForIdleSync();
        ui(() -> {
            View root = dialog.get().getWindow().getDecorView();
            require(root.getWidth()>0 && root.getHeight()>0, "Setup dialog not visible");
            java.util.ArrayList<View> matches = new java.util.ArrayList<>();
            root.findViewsWithText(matches, pairing ? "adb pair IP:PAIR_PORT" : "adb devices -l", View.FIND_VIEWS_WITH_TEXT);
            if (pairing || app.stateText.getText().toString().equals("On")) require(!matches.isEmpty(), "Missing setup command");
            if (!pairing && expectedEndpoint != null) {
                matches.clear();
                root.findViewsWithText(matches, "adb connect "+expectedEndpoint, View.FIND_VIEWS_WITH_TEXT);
                require(!matches.isEmpty(), "Connect command does not match active transport");
            }
            Bitmap bitmap = Bitmap.createBitmap(root.getWidth(),root.getHeight(),Bitmap.Config.ARGB_8888);
            root.draw(new Canvas(bitmap));
            try(FileOutputStream out=new FileOutputStream(new File(app.getExternalFilesDir(null),pairing?"pair.png":"setup.png"))){
                bitmap.compress(Bitmap.CompressFormat.PNG,100,out);
            } catch(IOException e){throw new RuntimeException(e);}
            dialog.get().dismiss();
        });
    }
    private void capture(String name,int width,int height){
        // A fresh, unattached native view avoids reusing the XR window's hardware display lists.
        ui(()->{
        app.createDashboard();
        ((ViewGroup)app.board.getParent()).removeView(app.board);
        DashboardLayout view=app.board;view.setPadding(0,0,0,0);
        forceLayoutTree(view);
        view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
        view.layout(0,0,width,height);app.refresh();
        view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));view.layout(0,0,width,height);
        for(String key:new String[]{"connections","quick","clock","batteryCard","memoryCard","credit","repo"}) {
            View control=view.views.get(key);
            require(control.getLeft()>=40 && control.getTop()>=40 && control.getRight()<=width-40
                    && control.getBottom()<=height-20,"Missing dashboard padding at "+key);
        }
        if (!view.narrow) {
            int inset=view.views.get("batteryGauge").getLeft()-view.views.get("batteryCard").getLeft();
            for(String key:new String[]{"thermal","storage","memory"}) {
                int other=view.views.get(key+"Gauge").getLeft()-view.views.get(key+"Card").getLeft();
                require(Math.abs(inset-other)<=1,"Misaligned gauge: "+key);
            }
        }
        View health=view.views.get("healthPanel");require(health.getBottom()<=height&&health.getTop()>view.scroll.getBottom(),"Health dock overlaps app grid");
        require(view.views.get("wifi").getWidth()==view.views.get("network").getWidth()
                &&view.views.get("wifi").getHeight()==view.views.get("network").getHeight(),"Icon dimensions");
        if(expectedEndpoint!=null) {
            require(expectedEndpoint.contentEquals(app.ipText.getText()),"Wrong displayed endpoint");
            require(app.ipText.getLayout().getLineEnd(0)==expectedEndpoint.length(),"Endpoint clipped");
            require(app.ipText.getLayout().getLineWidth(0)<=app.ipText.getWidth(),"Endpoint too wide");
        }
        if(name.equals("dashboard.png")||name.equals("compact.png")){
            app.ipText.setText("192.0.2.1:42133");
            app.renderDebugState(DebugState.ON);
            app.temperature.setText("33.0°C");
            app.thermal.setText("Normal");app.thermal.setTextColor(DashboardLayout.CYAN);
            app.copyButton.setAlpha(1f);
            app.board.badge((TextView)app.board.views.get("usbState"),true);
            app.usb.setText("Data Connected");((TextView)app.board.views.get("usbState")).setText("On");
            app.clock.setText(view.narrow?"Dec 11, 2026\n4:30 PM":"Dec 11, 2026    4:30 PM");
            String[] names={"Spatial Demo","Hand Input","XR Viewer","Audio Lab"};
            int[] icons={R.drawable.ic_launcher,R.drawable.ic_apps,R.drawable.ic_play,R.drawable.ic_network};
            view.grid.removeAllViews();
            for(int i=0;i<names.length;i++){
                LinearLayout tile=new LinearLayout(app);tile.setOrientation(LinearLayout.VERTICAL);
                ImageView icon=new ImageView(app);icon.setImageResource(icons[i]);
                tile.addView(icon,new LinearLayout.LayoutParams(-1,0,1));
                TextView label=new TextView(app);label.setText(names[i]);label.setMaxLines(1);label.setTextColor(Color.WHITE);label.setGravity(Gravity.CENTER);tile.addView(label);
                view.grid.addView(tile);
            }
            forceLayoutTree(view);
            view.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(height,View.MeasureSpec.EXACTLY));
            view.layout(0,0,width,height);
        }
        Bitmap image=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);view.draw(new Canvas(image));
        require(image.getPixel(0,0)==Color.BLACK && image.getPixel(0,height/2)==Color.BLACK,"Expected a black, borderless dashboard");
        if(!app.myApps){
            view.scroll.scrollTo(0,view.scroll.getHeight()/2);
            require(view.scroll.getScrollY()>0,"Need overflowing apps for clipping regression");
            Bitmap scrolled=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);view.draw(new Canvas(scrolled));
            for(int y=0;y<height;y++)for(int x=0;x<width;x++){
                if(x>=view.scroll.getLeft()&&x<view.scroll.getRight()&&y>=view.scroll.getTop()&&y<view.scroll.getBottom())continue;
                require(image.getPixel(x,y)==scrolled.getPixel(x,y),"Scrolled apps painted outside viewport at "+x+","+y);
            }
            try(FileOutputStream out=new FileOutputStream(new File(app.getExternalFilesDir(null),"scrolled-"+name))){scrolled.compress(Bitmap.CompressFormat.PNG,100,out);}catch(IOException e){throw new RuntimeException(e);}
            view.scroll.scrollTo(0,0);
        }
        try(FileOutputStream out=new FileOutputStream(new File(app.getExternalFilesDir(null),name))){image.compress(Bitmap.CompressFormat.PNG,100,out);}catch(IOException e){throw new RuntimeException(e);}
        app.setContentView(view);
        });
        waitForIdleSync();
    }
    private static void forceLayoutTree(View view) {
        view.forceLayout();view.invalidate();
        if(view instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++)forceLayoutTree(group.getChildAt(i));
    }
    private void verifyFavoriteDialog() throws InterruptedException {
        String pkg=getTargetContext().getPackageName();
        AtomicReference<Boolean> original=new AtomicReference<>();
        ui(()->original.set(app.apps.stream().filter(a->a.packageName().equals(pkg)).findFirst().orElseThrow().mine()));
        for(boolean expected:new boolean[]{!original.get(),original.get()}) {
            ui(()->{
                var entry=app.apps.stream().filter(a->a.packageName().equals(pkg)).findFirst().orElseThrow();
                DashboardDialog dialog=app.details(entry);
                var buttons=new java.util.ArrayList<View>();
                dialog.getWindow().getDecorView().findViewsWithText(buttons,
                        entry.mine()?"Remove from My Apps":"Add to My Apps",View.FIND_VIEWS_WITH_TEXT);
                require(buttons.size()==1,"Missing My Apps action");
                buttons.get(0).performClick();
            });
            boolean found=false;
            for(int i=0;i<50;i++) {
                AtomicReference<Boolean> matches=new AtomicReference<>(false);
                ui(()->matches.set(app.apps.stream().anyMatch(a->a.packageName().equals(pkg)&&a.mine()==expected)));
                if(matches.get()){found=true;break;}Thread.sleep(100);
            }
            require(found,"Favorite dialog did not update catalog");
            require(getTargetContext().getSharedPreferences("projects",0).getBoolean(pkg,!expected)==expected,"Favorite was not saved");
        }
    }
    private static void require(boolean ok,String message){if(!ok)throw new AssertionError(message);}
}
