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
    static final int CYAN = Color.rgb(82, 243, 245), MUTED = 0xffb5d8e1, WHITE = Color.rgb(241, 249, 250);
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
        add("frame",new View(context)).setBackground(panel(0x77192354,0x89161140,64));
        add("connections",new View(context)).setBackground(panel(0xd0353978,0xde171636,46));
        for(String key : new String[]{"battery","thermal","storage","memory"}) {
            add(key+"Card",new View(context)).setBackground(panel(0xeb373d81,0xee16173e,40));
        }
        add("footer",new View(context)).setBackground(panel(0xe215153f,0xf00c0929,40));
        add("batteryGauge",new Gauge(context,0xff29ffbe));
        add("thermalGauge",new Gauge(context,0xff29ceff));
        add("storageGauge",new Gauge(context,0xff539aff));
        add("memoryGauge",new Gauge(context,0xffbd93ff));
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
        TextView b = text(key, title, 27, primary ? Color.rgb(0, 40, 48) : WHITE, true);
        b.setGravity(Gravity.CENTER); b.setMaxLines(1); b.setClickable(true); b.setFocusable(true); b.setOnClickListener(action);
        b.setBackground(buttonBackground(primary));
        b.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info); info.setClassName(Button.class.getName());
            }
        });
        if (icon != 0) { b.setTag(icon); }
        return b;
    }
    private static final class Gauge extends View {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final int accent;
        float fraction;
        Gauge(Context context,int accent) {
            super(context);
            this.accent=accent;
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
        }
        @Override protected void onDraw(Canvas canvas) {
            float edge=getWidth()/16f, end=getWidth()-edge;
            paint.setStrokeWidth(edge*1.5f);
            paint.setColor(0x555ea6dc);
            canvas.drawArc(edge,edge,end,end,150,240,false,paint);
            paint.setColor(accent);
            canvas.drawArc(edge,edge,end,end,150,240*fraction,false,paint);
        }
    }
    void gauge(String key,long amount,long total) {
        Gauge gauge=(Gauge)views.get(key+"Gauge");
        gauge.fraction=total>0 ? Math.max(0,Math.min(1,(float)amount/total)) : 0;
        gauge.invalidate();
    }
    static Drawable panel(int top,int bottom,float radius) {
        GradientDrawable shape=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{top,bottom});
        shape.setCornerRadius(radius);
        shape.setStroke(2,0xbeb9ccff);
        return shape;
    }
    static Drawable buttonBackground(boolean primary) {
        Drawable shape=primary ? panel(0xff9effff,CYAN,80) : panel(0xcd424a91,0xe11e204c,80);
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x558affff),shape,null);
    }
    void selectTab(TextView tab,boolean selected) {
        tab.setSelected(selected);
        tab.setBackground(buttonBackground(selected));
        tab.setTextColor(selected ? 0xff001931 : WHITE);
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
        place("frame",14,14,designW-28,h-28);
        if (!narrow) {
            place("android",78,55,260,51); place("logo",354,55,345,51);
            place("clock",740,45,460,70); place("quick",1235,48,270,64);
            place("connections",60,137,1466,126);
            place("network",91,168,64,64); place("usbTitle",172,157,195,40);
            place("usbState",373,157,103,40); place("usb",172,197,325,50);
            place("wifi",492,168,64,64); place("debugTitle",574,157,245,40);
            place("state",825,157,120,40); place("ip",574,197,370,50);
            place("copy",950,167,145,66); place("open",1110,167,150,66);
            place("pair",1275,167,226,66);
            place("mine",542,288,245,68); place("all",799,288,245,68);
            place("info",1280,288,220,68);
            place("apps",73,374,1440,h-640);
        } else {
            place("android",45,45,183,36);place("logo",240,45,241,36);place("clock",495,24,250,80);
            place("connections",32,120,736,335);
            place("network",55,146,60,60);place("usbTitle",130,132,202,40);place("usbState",338,132,135,40);
            place("usb",130,172,350,52);place("quick",490,144,258,72);
            place("wifi",55,256,60,60);place("debugTitle",130,240,243,40);place("state",380,240,108,40);
            place("ip",130,280,350,52);place("open",490,254,258,72);
            place("info",52,360,208,66);place("pair",275,360,250,66);place("copy",540,360,208,66);
            place("mine",150,480,245,68);place("all",405,480,245,68);
            place("apps",40,560,720,h-834);
        }
        float y=h-250;
        place("healthPanel",36,y,designW-72,162);
        String[] keys={"battery","thermal","storage","memory"};
        for(int i=0;i<keys.length;i++) {
            String key=keys[i];
            float x=narrow?40+i*182:61+i*370;
            place(key+"Card",x,y,narrow?174:354,162);
            if(!narrow) {
                place(key+"Gauge",x+14,y+28,116,116);
                place(key+"Icon",x+47,y+61,50,50);
            }
            float left=x+(narrow?15:145), labelWidth=narrow?144:195;
            place(key+"Label",left,y+(i==0?16:30),labelWidth,38);
            place(key,left,y+(i==0?54:70),labelWidth,50);
            if(i==0) place("charging",left,y+104,labelWidth,38);
        }
        place("footer",designW/2-248,h-84,496,58);
        place("credit",designW/2-225,h-81,278,52);place("bar",designW/2+64,h-81,12,52);place("repo",designW/2+85,h-81,150,52);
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
        int gap=Math.round(20*scale);
        int tile=Math.round(boxes.get("apps")[2]*scale)/columns - 2*gap;
        for(int i=0;i<grid.getChildCount();i++) {
            View child=grid.getChildAt(i); GridLayout.LayoutParams lp=new GridLayout.LayoutParams(GridLayout.spec(i/columns),GridLayout.spec(i%columns));
            lp.width=tile;lp.height=tile;lp.setMargins(Math.round(20*scale),Math.round(20*scale),gap,Math.round(20*scale));
            if (child.getLayoutParams()==null || child.getLayoutParams().width!=tile || child.getLayoutParams().height!=tile || !((GridLayout.LayoutParams)child.getLayoutParams()).columnSpec.equals(lp.columnSpec) || !((GridLayout.LayoutParams)child.getLayoutParams()).rowSpec.equals(lp.rowSpec)) child.setLayoutParams(lp);
            if(child instanceof LinearLayout tileView){
                ((TextView)tileView.getChildAt(1)).setTextSize(TypedValue.COMPLEX_UNIT_PX,26*scale);
                int inset=Math.round(21*scale);
                tileView.getChildAt(0).setPadding(inset,inset,inset,inset);
            }
        }
        grid.setColumnCount(columns);
        float[] area=boxes.get("apps");
        int emptyColumns=Math.max(0,columns-grid.getChildCount());
        int inset=Math.round(emptyColumns*(tile+2*gap)/2f);
        scroll.setPadding(inset,0,inset,0);
        scroll.measure(MeasureSpec.makeMeasureSpec(Math.round(area[2]*scale),MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(Math.round(area[3]*scale),MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        for(var e:views.entrySet()) {float[] box=boxes.get(e.getKey());if(box==null)continue;
            int offset=Math.max(0,Math.round((getWidth()-getPaddingLeft()-getPaddingRight()-(narrow?800:1586)*scale)/2));
            int x=getPaddingLeft()+offset+Math.round(box[0]*scale),y=getPaddingTop()+Math.round(box[1]*scale);
            e.getValue().layout(x,y,x+Math.round(box[2]*scale),y+Math.round(box[3]*scale));}
    }
}
