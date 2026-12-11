package com.lancelarsen.xrhelper;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
import android.view.*;
import android.widget.*;
import android.util.TypedValue;
import java.util.*;

/** Native views positioned in the selected design's coordinate system; app grid alone scrolls. */
final class DashboardLayout extends ViewGroup {
    static final int CYAN = Color.rgb(82, 243, 245), WHITE = Color.rgb(241, 249, 250);
    final Map<String, View> views = new LinkedHashMap<>();
    private final Map<TextView, Float> sizes = new HashMap<>();
    private final Map<String, float[]> boxes = new HashMap<>();
    final GridLayout grid;
    final ScrollView scroll;
    boolean narrow;
    float scale;
    DashboardLayout(Context context) {
        super(context);
        setBackgroundResource(R.drawable.dashboard_background);
        // Clip the ScrollView itself to its viewport, including hardware-accelerated drawing.
        // Its own clipChildren setting only clips the grid's descendants.
        setClipChildren(true);
        grid = new GridLayout(context); grid.setUseDefaultMargins(false);
        scroll = new ScrollView(context); scroll.setFillViewport(false); scroll.setClipToPadding(true); scroll.setClipChildren(true);
        scroll.addView(grid); add("apps", scroll);
    }
    <T extends View> T add(String key, T view) { views.put(key, view); addView(view); return view; }
    TextView text(String key, String content, float size, int color, boolean bold) {
        TextView t = new TextView(getContext()); t.setText(content); t.setTextColor(color);
        t.setTypeface(getResources().getFont(R.font.outfit));
        t.setFontVariationSettings(bold ? "'wght' 650" : "'wght' 400");
        t.setGravity(Gravity.CENTER_VERTICAL); t.setIncludeFontPadding(false);
        sizes.put(t, size); add(key, t); return t;
    }
    ImageView icon(String key, int resource) {
        ImageView v = new ImageView(getContext()); v.setImageResource(resource); v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); return add(key, v);
    }
    TextView button(String key, String title, boolean primary, int icon, OnClickListener action) {
        TextView b = text(key, title, 30, primary ? Color.rgb(0, 40, 48) : WHITE, true);
        b.setGravity(Gravity.CENTER); b.setClickable(true); b.setFocusable(true); b.setOnClickListener(action);
        b.setBackground(buttonBackground(primary));
        b.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info); info.setClassName(Button.class.getName());
            }
        });
        if (icon != 0) { b.setTag(icon); }
        return b;
    }
    static Drawable buttonBackground(boolean primary) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                primary ? new int[]{0xff7bfbfa, CYAN} : new int[]{0xff063d4b,0xff032a36});
        shape.setCornerRadius(80); if (!primary) shape.setStroke(2, CYAN);
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x558affff),shape,null);
    }
    static Drawable glass(boolean selected) {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{selected ? 0xff155674 : 0xff074252, 0xff032c3a});
        shape.setCornerRadius(32); shape.setStroke(selected ? 3 : 2, selected ? CYAN : 0xff26899c);
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x558affff),shape,null);
    }
    void place(String key, float x, float y, float w, float h) { boxes.put(key,new float[]{x,y,w,h}); }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(width,height);
        int usableW = width-getPaddingLeft()-getPaddingRight(), usableH=height-getPaddingTop()-getPaddingBottom();
        narrow = usableW < usableH || usableW / getResources().getDisplayMetrics().density < 700;
        float designW = narrow ? 800 : 1586;
        scale = Math.min(usableW/designW, usableH/(narrow?1000f:835f));
        float h = usableH/scale;
        boxes.clear();
        if (!narrow) {
            place("android",44,30,211,74); place("logo",267,37,396,60);
            place("clock",700,30,556,74); place("quick",1280,35,265,64);
            place("topLine",40,130,1506,3);place("bottomLine",40,284,1506,3);
            place("network",40,169,74,74);place("usb",125,154,305,100);place("divideA",440,156,2,104);
            place("wifi",455,169,74,74);place("debugTitle",540,151,283,42);place("state",831,151,103,42);
            place("ip",540,198,411,65);
            place("open",967,173,152,70);place("pair",1132,173,253,70);place("copy",1398,173,150,70);
            place("appsIcon",50,330,54,54);place("appsTitle",130,318,540,76);
            place("info",1085,322,245,70);place("all",1350,322,195,70);
            place("apps",64,408,1480,Math.max(0,h-408-204));
            float y=h-199;
            place("healthPanel",20,y,1546,138);place("healthIcon",58,y+37,70,64);
            place("batteryIcon",165,y+37,64,64);place("batteryLabel",246,y+22,150,40);place("charging",246,y+68,160,44);place("battery",405,y+37,105,64);
            place("healthDividerA",528,y+25,2,88);place("healthDividerB",853,y+25,2,88);place("healthDividerC",1222,y+25,2,88);
            place("thermalIcon",565,y+37,64,64);place("thermalLabel",649,y+22,185,40);place("thermal",649,y+68,185,44);
            place("storageIcon",883,y+37,64,64);place("storageLabel",965,y+22,240,40);place("storage",965,y+68,240,44);
            place("memoryLabel",1270,y+22,245,40);place("memory",1270,y+68,253,44);
        } else {
            place("android",25,24,151,66);place("logo",185,35,275,44);place("clock",485,18,285,80);
            place("topLine",25,111,750,3);place("bottomLine",25,450,750,3);
            place("network",30,137,64,64);place("usb",112,122,345,92);place("quick",495,134,270,72);
            place("wifi",30,263,64,64);place("debugTitle",112,232,296,44);place("state",416,232,111,44);
            place("ip",112,280,405,65);place("open",550,248,215,72);
            place("info",30,359,222,66);place("pair",270,359,269,66);place("copy",555,359,210,66);
            place("appsIcon",30,486,44,44);place("appsTitle",95,478,350,62);place("all",570,478,195,62);
            place("apps",24,557,752,Math.max(0,h-557-237));
            float y=h-232;
            place("healthPanel",15,y,770,169);place("healthIcon",35,y+60,50,50);
            String[] keys={"battery","thermal","storage","memory"};
            for(int i=0;i<keys.length;i++){
                float x=100+i*170;
                place(keys[i]+"Label",x,y+26,160,36);place(keys[i],x,y+66,160,49);
            }
            place("charging",100,y+115,161,34);
        }
        place("credit",designW/2-225,h-58,278,52);place("bar",designW/2+64,h-58,12,52);place("repo",designW/2+85,h-58,150,52);
        float fontScale = Math.min(getResources().getConfiguration().fontScale,1.3f);
        for (var e:sizes.entrySet()) {
            TextView t=e.getKey(); t.setTextSize(TypedValue.COMPLEX_UNIT_PX,e.getValue()*scale*fontScale);
            t.setAutoSizeTextTypeUniformWithConfiguration(Math.max(10,Math.round(18*scale)),Math.max(11,Math.round(e.getValue()*scale*fontScale)),1,TypedValue.COMPLEX_UNIT_PX);
            if(t.getTag() instanceof Integer) {
                Drawable d=getContext().getDrawable((Integer)t.getTag()).mutate(); d.setTint(t.getCurrentTextColor());
                int s=Math.round(30*scale);d.setBounds(0,0,s,s);t.setCompoundDrawables(d,null,null,null);
                t.setPadding(Math.round(15*scale),0,Math.round(15*scale),0);t.setCompoundDrawablePadding(Math.round(10*scale));
            }
        }
        // Apply typography before measuring so resized health labels use their current bounds.
        for (var e : views.entrySet()) {
            float[] b=boxes.get(e.getKey()); View v=e.getValue();
            v.setVisibility(b==null ? GONE : VISIBLE);
            if(b!=null) v.measure(MeasureSpec.makeMeasureSpec(Math.max(0,Math.round(b[2]*scale)),MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(Math.max(0,Math.round(b[3]*scale)),MeasureSpec.EXACTLY));
        }
        int columns=narrow?3:6; grid.setColumnCount(Math.max(columns,grid.getColumnCount()));
        int tile=Math.round((narrow?196:200)*scale), gap=Math.round(20*scale);
        for(int i=0;i<grid.getChildCount();i++) {
            View child=grid.getChildAt(i); GridLayout.LayoutParams lp=new GridLayout.LayoutParams(GridLayout.spec(i/columns),GridLayout.spec(i%columns));
            lp.width=tile;lp.height=tile;lp.setMargins(Math.round(20*scale),Math.round(20*scale),gap,Math.round(20*scale));
            if (child.getLayoutParams()==null || child.getLayoutParams().width!=tile || child.getLayoutParams().height!=tile || !((GridLayout.LayoutParams)child.getLayoutParams()).columnSpec.equals(lp.columnSpec) || !((GridLayout.LayoutParams)child.getLayoutParams()).rowSpec.equals(lp.rowSpec)) child.setLayoutParams(lp);
            if(child instanceof LinearLayout tileView){
                ((TextView)tileView.getChildAt(1)).setTextSize(TypedValue.COMPLEX_UNIT_PX,25*scale);
                tileView.getChildAt(0).setPadding(0,0,0,Math.round(8*scale));
            }
        }
        grid.setColumnCount(columns);
        float[] area=boxes.get("apps");
        scroll.measure(MeasureSpec.makeMeasureSpec(Math.round(area[2]*scale),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.round(area[3]*scale),MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        for(var e:views.entrySet()) {float[] box=boxes.get(e.getKey());if(box==null)continue;
            int offset=Math.max(0,Math.round((getWidth()-getPaddingLeft()-getPaddingRight()-(narrow?800:1586)*scale)/2));
            int x=getPaddingLeft()+offset+Math.round(box[0]*scale),y=getPaddingTop()+Math.round(box[1]*scale);
            e.getValue().layout(x,y,x+Math.round(box[2]*scale),y+Math.round(box[3]*scale));}
    }
}
