package com.nekros.privateapp;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.io.File;

public final class CharacterView extends View {
    private final Paint p=new Paint(3);
    private final boolean girl;
    private Bitmap photo;
    public CharacterView(Context c,boolean girl){super(c);this.girl=girl;setLayerType(View.LAYER_TYPE_SOFTWARE,null);}
    public void setPhoto(String path){try{photo=BitmapFactory.decodeFile(path);invalidate();}catch(Exception ignored){}}
    private void fill(Canvas c,int color,float l,float t,float r,float b,float radius){p.setColor(color);p.setStyle(Paint.Style.FILL);c.drawRoundRect(l,t,r,b,radius,radius,p);}
    @Override protected void onDraw(Canvas raw){
        super.onDraw(raw);Canvas c=raw;float sx=getWidth()/112f,sy=getHeight()/138f;c.save();c.scale(sx,sy);
        p.setShader(new LinearGradient(0,0,112,138,0xFFFFE8F3,0xFFEDE7FF,Shader.TileMode.CLAMP));c.drawRoundRect(3,3,109,135,24,24,p);p.setShader(null);
        if(photo!=null){p.setColor(0xffffffff);c.drawCircle(56,58,34,p);Rect src=new Rect(0,0,photo.getWidth(),photo.getHeight());RectF dst=new RectF(22,24,90,92);c.save();Path clip=new Path();clip.addCircle(56,58,34,Path.Direction.CW);c.clipPath(clip);c.drawBitmap(photo,src,dst,p);c.restore();c.restore();return;}
        int hair=girl?0xFF553B67:0xFF46354D,skin=0xFFFFD8C5,cloth=girl?0xFFE987B9:0xFF7E9FE0;
        // hair behind face
        p.setColor(hair);c.drawCircle(56,52,34,p);c.drawRoundRect(22,44,90,91,24,24,p);
        // ears and face
        p.setColor(skin);c.drawCircle(27,60,8,p);c.drawCircle(85,60,8,p);c.drawRoundRect(29,25,83,88,25,25,p);
        // fringe
        p.setColor(hair);Path fringe=new Path();fringe.moveTo(25,50);fringe.quadTo(28,15,56,20);fringe.quadTo(86,17,88,50);fringe.quadTo(70,39,57,44);fringe.quadTo(39,37,25,50);fringe.close();c.drawPath(fringe,p);
        // body
        p.setColor(cloth);RectF body=new RectF(17,91,95,148);c.drawRoundRect(body,26,26,p);
        // eyes
        p.setColor(0xFF35283B);c.drawCircle(44,59,3.1f,p);c.drawCircle(68,59,3.1f,p);
        p.setColor(0xFFFFA3B9);c.drawCircle(36,69,5,p);c.drawCircle(76,69,5,p);
        p.setColor(0xFF9A566B);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);c.drawArc(49,67,64,79,15,150,false,p);p.setStyle(Paint.Style.FILL);
        if(girl){p.setColor(0xFFFFC4DE);Path bow=new Path();bow.moveTo(77,30);bow.quadTo(96,14,94,34);bow.quadTo(88,41,77,30);bow.moveTo(78,31);bow.quadTo(65,13,65,32);bow.quadTo(70,41,78,31);c.drawPath(bow,p);p.setColor(0xFFFF8DBB);c.drawCircle(78,31,4,p);}
        else{p.setColor(0xFF6C5A77);c.drawRoundRect(34,17,78,28,7,7,p);}
        c.restore();
    }
}
