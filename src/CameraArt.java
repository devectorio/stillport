package dev.stillport;

import android.content.Context;
import android.graphics.*;
import android.view.View;

import static dev.stillport.Main.*;

/** The dashboard graphic is local vector artwork, never a private photograph. */
final class CameraArt extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private int light=0xff8b9f9e;
    CameraArt(Context context){super(context);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);}
    void signal(int color){if(color!=light){light=color;invalidate();}}
    private void color(int tint){paint.setShader(null);paint.setColor(tint);paint.setStyle(Paint.Style.FILL);}
    private void round(float x,float y,float w,float h,float r,int tint){
        color(tint);box(x,y,w,h,r);
    }
    private void box(float x,float y,float w,float h,float r){out.drawRoundRect(x,y,x+w,y+h,r,r,paint);}
    private Canvas out;
    private void grad(float x,float y,float xx,float yy,int... stops){
        color(Color.WHITE);
        paint.setShader(new LinearGradient(x,y,xx,yy,stops,null,Shader.TileMode.CLAMP));
    }
    private void dot(float x,float y,float r,int tint){color(tint);out.drawCircle(x,y,r,paint);}
    private void shine(float x,float y,float r,int... stops){
        color(Color.WHITE);
        paint.setShader(new RadialGradient(x,y,r,stops,null,Shader.TileMode.CLAMP));
        out.drawCircle(x,y,r,paint);
    }
    private void ring(float r,float width,int tint){
        color(tint);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);out.drawCircle(0,0,r,paint);
    }
    private void bracket(float x,float y,float sx,float sy){
        out.save();out.translate(x,y);out.scale(sx,sy);
        color(0x669ee7c1);paint.setStrokeWidth(1.5f);paint.setStyle(Paint.Style.STROKE);
        path.reset();path.moveTo(0,12);path.lineTo(0,5);path.quadTo(0,0,5,0);path.lineTo(12,0);
        out.drawPath(path,paint);out.restore();
    }
    protected void onDraw(Canvas c){
        out=c;c.save();
        float scale=Math.min(getWidth()/318f,getHeight()/156f);
        c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
        c.save();c.scale(1,.48f);shine(0,0,154,0x345bb99a,0x185cac9b,0x005cb09b);c.restore();
        for(int i=-17;i<=17;i++)for(int j=-7;j<=7;j++)
            if(Math.abs(i)>11)dot(i*9,j*9,.63f,0x3379cba5);
        bracket(-135,-58,1,1);bracket(135,-58,-1,1);bracket(-135,58,1,-1);bracket(135,58,-1,-1);
        c.save();c.translate(0,52);c.scale(1,.118f);
        shine(0,0,113,0xe0000506,0x9a020909,0x00010606);c.restore();
        // Stepped top deck, shutter, milled control dial.
        grad(-64,-53,-64,-45,0xff878e90,0xff1e2225,0xff0d1012);box(-82,-54,24,9,3);
        round(-84,-50,30,5,2,0xff474e50);
        grad(-40,-55,-40,-44,0xffb5bfc3,0xff444f50,0xff11161a);box(-50,-56,28,13,2);
        for(int j=-49;j<-22;j+=2)round(j,-54,.9f,7,.4f,0xff141c1e);
        round(16,-50,52,5,2,0xff687476);
        grad(-88,-48,-88,52,0xff949f9d,0xff333e3c,0xff131717,0xff070a0b);
        box(-100,-47,200,99,11);
        grad(-90,-44,70,0,0xff535c5d,0xff202829,0xff41494b,0xff242929);box(-99,-45.7f,198,94,10);
        round(-99,-23,198,71,9,0xff101416);
        round(-99,-25,198,11,1,0xff151d20);
        for(int row=0;row<30;row++)for(int j=0;j<85;j++)
            if(j<30||j>75)dot(-94+j*2.22f+(row%2),-21+row*2.17f,.59f,((j+row)%3==0)?0x254a5959:0x33364343);
        round(-98,-25,195,.8f,.3f,0xff070b0c);
        grad(-98,0,-71,0,0xff0b0f10,0xff3e494b,0xff1f2729,0xff050809);box(-98,-32,30,79,7);
        for(int j=0;j<9;j++)round(-94+j*2.4f,-28,.75f,71,.38f,0x4114201f);
        grad(-56,-39,-54,-29,0xff080e10,0xff536060);box(-57,-40,29,10,2);
        round(-56,-39,27,8,1.5f,0xffd3dfd4);
        for(int j=0;j<12;j++)round(-54+j*2,-39,.65f,8,0,0x99435251);
        dot(-43,10,5.7f,0xff111415);dot(-43,10,4.7f,0xffed9c49);
        dot(84,-34,4,0xff071311);dot(84,-34,2.6f,light);shine(84,-34,7,(light&0xffffff)|0x60000000,0);
        c.translate(22,5);
        dot(0,2,58,0x77000000);
        grad(-34,-43,38,50,0xffd6dcd7,0xff454f53,0xff071012,0xff707c7a);
        c.drawCircle(0,0,56,paint);
        dot(0,0,54,0xff161e20);
        for(int j=0;j<144;j++){c.rotate(2.5f);round(-.42f,-53,.85f,4,.3f,j<36||j>111?0xff566465:0xff303c3d);}
        ring(48,1.6f,0xff050a0d);ring(46,1,0xff738280);ring(43,4,0xff0a1013);
        ring(39.2f,.8f,0xff405051);
        grad(-27,-29,30,29,0xff859392,0xff213538,0xff050b0d,0xff525d61);
        c.drawCircle(0,0,37,paint);dot(0,0,35,0xff070b11);
        shine(0,0,32,0xff050e13,0xff193345,0xff245261,0xff071b23,0xff18383b);
        ring(30,.6f,0xff5f8585);ring(24,1,0x88182631);
        for(int i=0;i<9;i++){
            color(0x5520404b);path.reset();path.moveTo(12,0);path.lineTo(13,11);path.lineTo(26,1);path.lineTo(24,-5);path.close();c.drawPath(path,paint);c.rotate(40);
        }
        dot(0,0,12,0xff050e14);ring(13,1.1f,0xff102d32);
        shine(-11,-12,16,0x8093f0dc,0x384cb7a6,0x0057adbc);
        dot(-13,-13,4.4f,0x76d7fff0);dot(-6,-18,1.9f,0x91d4ffe6);
        shine(14,12,11,0x987369f1,0x006f70c6);
        c.restore();out=null;
    }
}
