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
    private static final int SIDE_PX = 40, TOP_PX = 40, BOTTOM_PX = 20;
    boolean narrow;
    float scale;
    DashboardLayout(Context context) {
        super(context);
        setBackgroundColor(Color.BLACK);
        add("connections",new View(context)).setBackground(panel(0xe3293552,0xea131933,46));
        for(String key : new String[]{"battery","thermal","storage","memory"}) {
            add(key+"Card",new View(context)).setBackground(panel(0xe42d3e5c,0xed0c192d,53));
        }
        add("tabs",new View(context)).setBackground(panel(0xd038476b,0xe923263f,40));
        for(int i=0;i<7;i++) add("line"+i,new View(context)).setBackgroundColor(0x86cbdcff);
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
        if(key.equals("clock") || key.equals("credit") || key.equals("repo") || key.equals("bar"))
            t.setShadowLayer(6,0,1,Color.BLACK);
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
            paint.setShader(null);
            paint.setColor(0x555ea6dc);
            canvas.drawArc(edge,edge,end,end,150,240,false,paint);
            paint.setAlpha(255);
            paint.setShader(new LinearGradient(getWidth(),0,getWidth()/2f,getHeight()/2f,Color.WHITE,accent,Shader.TileMode.CLAMP));

            canvas.drawArc(edge,edge,end,end,150,240*fraction,false,paint);
        }
    }
    void gauge(String key,long amount,long total) {
        Gauge gauge=(Gauge)views.get(key+"Gauge");
        gauge.fraction=total>0 ? Math.max(0,Math.min(1,(float)amount/total)) : 0;
        gauge.invalidate();
    }
    static Drawable panel(int top,int bottom,float radius) {
        return new Drawable() {
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override public void draw(Canvas canvas) {
                Rect bounds=getBounds();
                float w=bounds.width(),h=bounds.height();
                if(w==0 || h==0)return;
                canvas.save();
                canvas.translate(bounds.left,bounds.top);
                float unit=Math.min(1.5f,h/(radius==53?160:radius==46?115:65));
                float r=Math.min(h/2,radius*unit);
                paint.setStyle(Paint.Style.FILL);
                paint.setShader(new LinearGradient(0,0,0,h,top,bottom,Shader.TileMode.CLAMP));
                canvas.drawRoundRect(0,0,w,h,r,r,paint);
                paint.setStyle(Paint.Style.STROKE);
                paint.setShader(new LinearGradient(0,0,w,h,new int[]{0xffa3faff,0xffffffff,0xfff2baff,0xffc8efff,0xffd99aff},null,Shader.TileMode.CLAMP));
                for(int i=12;i>0;i--){
                    float d=i*unit;
                    paint.setStrokeWidth(d*2);
                    paint.setAlpha(i==1?245:14);
                    canvas.drawRoundRect(d,d,w-d,h-d,r-d,r-d,paint);
                }
                if(radius==53 || radius==46) {
                    paint.setShader(new LinearGradient(0,0,w,0,
                            new int[]{0xff70fffa,0x00a5cfff,0x00a9beff,0xffcb88ff},null,Shader.TileMode.CLAMP));
                    for(int i=1;i<=20;i++) {
                        float d=i*unit;
                        paint.setStrokeWidth(2*d);
                        paint.setAlpha((20-i)/2);
                        canvas.drawRoundRect(d,d,w-d,h-d,r-d,r-d,paint);
                    }
                }
                paint.setAlpha(255);
                canvas.restore();
            }
            @Override public void setAlpha(int alpha) {paint.setAlpha(alpha);}
            @Override public void setColorFilter(ColorFilter filter) {paint.setColorFilter(filter);}
            @Override public int getOpacity() {return PixelFormat.TRANSLUCENT;}
        };
    }
    static Drawable buttonBackground(boolean primary) {
        Drawable shape=primary ? panel(0xff9effff,CYAN,80) : panel(0xdf334361,0xee121b34,80);
        return new RippleDrawable(android.content.res.ColorStateList.valueOf(0x558affff),shape,null);
    }
    void badge(TextView label,boolean on) {
        label.setGravity(Gravity.CENTER);
        label.setTextColor(0xff090827);
        label.setBackground(panel(on?0xff99ffef:0xffffe0b0,on?CYAN:0xffffbf7b,32));
    }
    void selectTab(TextView tab,boolean selected) {
        tab.setSelected(selected);
        tab.setBackground(selected ? buttonBackground(true) : null);
        tab.setTextColor(selected ? 0xff001931 : WHITE);
    }
    void place(String key, float x, float y, float w, float h) { boxes.put(key,new float[]{x,y,w,h}); }
    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(width,height);
        int usableW = width-getPaddingLeft()-getPaddingRight(), usableH=height-getPaddingTop()-getPaddingBottom();
        // System insets come from view padding. Apply physical pixel margins inside those insets.
        usableW=Math.max(1,usableW-2*SIDE_PX);
        usableH=Math.max(1,usableH-TOP_PX-BOTTOM_PX);
        narrow = usableW < usableH || usableW / getResources().getDisplayMetrics().density < 700;
        float designW = narrow ? 800 : 1586;
        // Fit the controls themselves into the inset-safe area, trimming the old frame margins.
        float trimX=narrow?32:67, trimTop=narrow?24:63, trimBottom=50;
        float minHeight=narrow?1000:835;
        scale=Math.min(usableW/(designW-2*trimX),usableH/(minHeight-trimTop-trimBottom));
        float h=usableH/scale+trimTop+trimBottom;
        boxes.clear();
        if (!narrow) {
            place("android",105,65,267,49); place("logo",378,68,326,50);
            place("clock",730,63,432,62); place("line0",1189,81,2,28);
            place("quick",1217,63,292,61);
            place("connections",78,151,1431,115);
            place("network",133,166,78,78); place("usbTitle",225,163,175,40);
            place("usbState",408,167,60,32); place("usb",225,195,303,50);
            place("line1",529,173,2,68); place("line2",1070,173,2,68);
            place("wifi",569,166,78,78); place("debugTitle",667,162,217,40);
            place("state",892,167,58,32); place("ip",667,195,287,50);
            place("copy",959,195,57,51); place("pair",1121,171,353,72);
            place("apps",73,374,1440,h-652);
        } else {
            place("android",45,45,183,36);place("logo",240,45,241,36);place("clock",495,24,250,80);
            place("connections",32,120,736,244);
            place("network",55,146,60,60);place("usbTitle",130,132,192,40);place("usbState",332,136,80,32);
            place("usb",130,172,350,52);place("quick",450,144,298,72);
            place("wifi",55,256,60,60);place("debugTitle",130,240,220,40);place("state",355,244,80,32);
            place("ip",130,280,304,52);place("copy",445,277,56,56);place("pair",513,254,235,72);
            place("apps",40,470,720,h-748);
        }
        float center=designW/2, tabsY=narrow?385:292;
        place("tabs",center-262,tabsY,524,72);
        place("mine",center-254,tabsY+6,267,60); place("all",center+13,tabsY+6,242,60);
        float y=h-268;
        place("healthPanel",36,y,designW-72,160);
        String[] keys={"battery","thermal","storage","memory"};
        for(int i=0;i<keys.length;i++) {
            String key=keys[i];
            float x=narrow?40+i*182:new float[]{67,439,800,1165}[i];
            place(key+"Card",x,y,narrow?174:(i==1?343:354),160);
            if(!narrow) {
                float gaugeX=x+(i==0?47:25);
                place("line"+(i+3),gaugeX+138,y+34,2,79);
                place(key+"Gauge",gaugeX,y+23,128,128);
                place(key+"Icon",gaugeX+34,y+55,60,60);
            }
            float left=x+(narrow?15:i==0?202:178), labelWidth=narrow?144:i==0?142:162;
            place(key+"Label",left,y+22,labelWidth,38);
            place(key,left,y+(i==0?55:62),labelWidth,50);
            if(i==0) place("charging",left,y+98,labelWidth,38);
        }
        place("credit",center-245,h-102,297,52);place("bar",center+68,h-102,12,52);place("repo",center+96,h-102,155,52);
        for(float[] box:boxes.values()) box[1]-=trimTop;
        float fontScale = Math.min(getResources().getConfiguration().fontScale,1.3f);
        for (var e:sizes.entrySet()) {
            TextView t=e.getKey(); t.setTextSize(TypedValue.COMPLEX_UNIT_PX,e.getValue()*scale*fontScale);
            t.setAutoSizeTextTypeUniformWithConfiguration(Math.max(10,Math.round(18*scale)),Math.max(11,Math.round(e.getValue()*scale*fontScale)),1,TypedValue.COMPLEX_UNIT_PX);
            if(t.getTag() instanceof Integer) {
                Drawable d=getContext().getDrawable((Integer)t.getTag()).mutate(); d.setTint(t.getCurrentTextColor());
                int s=Math.round((t==views.get("copy")?34:41)*scale);d.setBounds(0,0,s,s);t.setCompoundDrawables(d,null,null,null);
                int pad=Math.round((t==views.get("copy")?11:narrow?12:t==views.get("pair")?45:t==views.get("mine")?46:32)*scale);
                t.setPadding(pad,0,t==views.get("copy")?0:pad,0);t.setCompoundDrawablePadding(0);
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
            // Horizontal centering already includes both edge margins.
            int offset=Math.round((getWidth()-getPaddingLeft()-getPaddingRight()-(narrow?800:1586)*scale)/2);
            int x=getPaddingLeft()+offset+Math.round(box[0]*scale),y=getPaddingTop()+TOP_PX+Math.round(box[1]*scale);
            e.getValue().layout(x,y,x+Math.round(box[2]*scale),y+Math.round(box[3]*scale));}
    }
}
