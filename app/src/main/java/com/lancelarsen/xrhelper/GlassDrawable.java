package com.lancelarsen.xrhelper;

import android.content.res.Resources;
import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Nine-slice rendering of generated glass artwork, keeping rounded edges crisp as panels resize. */
final class GlassDrawable extends Drawable {
    private final Bitmap bitmap;
    private final Rect source;
    private final int cap;
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Rect src=new Rect(), dst=new Rect();
    GlassDrawable(Resources resources,int id,Rect source,int cap){this.bitmap=BitmapFactory.decodeResource(resources,id);this.source=source==null?new Rect(0,0,bitmap.getWidth(),bitmap.getHeight()):source;this.cap=cap;}
    @Override public void draw(Canvas canvas){
        Rect b=getBounds();int corner=Math.min(Math.min(b.width(),b.height())/2,Math.round(cap*b.height()/(float)source.height()));
        int[] sx={source.left,source.left+cap,source.right-cap,source.right};int[] sy={source.top,source.top+cap,source.bottom-cap,source.bottom};
        int[] dx={b.left,b.left+corner,b.right-corner,b.right};int[] dy={b.top,b.top+corner,b.bottom-corner,b.bottom};
        for(int y=0;y<3;y++)for(int x=0;x<3;x++){src.set(sx[x],sy[y],sx[x+1],sy[y+1]);dst.set(dx[x],dy[y],dx[x+1],dy[y+1]);canvas.drawBitmap(bitmap,src,dst,paint);}
    }
    @Override public void setAlpha(int alpha){paint.setAlpha(alpha);invalidateSelf();}
    @Override public void setColorFilter(ColorFilter filter){paint.setColorFilter(filter);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
