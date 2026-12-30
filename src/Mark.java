package dev.stillport;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import static dev.stillport.Main.*;

final class Mark extends View {
    final String type;
    final Paint pen=new Paint(1);
    Mark(Context context,String type,int tint){
        super(context);this.type=type;pen.setColor(tint);pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeWidth(1.75f);pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    protected void onDraw(Canvas c){
        c.save();c.translate(getWidth()/2f,getHeight()/2f);float f=Math.min(getWidth(),getHeight())/24f;c.scale(f,f);
        switch(type){
            case "lens":
                c.drawCircle(0,0,10,pen);c.rotate(-20);
                for(int j=0;j<6;j++){c.drawLine(-3,-9,5,-2,pen);c.rotate(60);}
                break;
            case "settings":
                c.drawCircle(0,0,3.3f,pen);c.drawCircle(0,0,7.5f,pen);
                for(int j=0;j<8;j++){c.drawLine(0,-8,0,-10,pen);c.rotate(45);}
                break;
            case "wifi":
                for(int j=1;j<=3;j++)c.drawArc(-j*4,7-j*4,j*4,7+j*4,220,100,false,pen);
                c.drawPoint(0,7,pen);break;
            case "link":
                Path path=new Path();path.moveTo(-6,-5);path.lineTo(6,5);path.lineTo(0,10);
                path.lineTo(0,-10);path.lineTo(6,-5);path.lineTo(-6,5);c.drawPath(path,pen);break;
            case "location":
                c.drawCircle(0,0,7.3f,pen);c.drawCircle(0,0,2,pen);
                for(int j=0;j<4;j++){c.drawLine(0,-8,0,-10,pen);c.rotate(90);}break;
            case "card":
                Path edge=new Path();
                edge.moveTo(-7,-4);edge.lineTo(-2,-10);edge.lineTo(7,-10);edge.lineTo(7,10);
                edge.lineTo(-7,10);edge.close();c.drawPath(edge,pen);
                for(int x=0;x<=4;x+=4)c.drawLine(x,-6,x,-3,pen);
                c.drawLine(-3,5,3,5,pen);break;
            case "photos":
                c.drawRoundRect(-6,-9,10,6,3,3,pen);c.drawCircle(-1,-4,1.25f,pen);
                c.drawLine(-5,4,3,-2,pen);c.drawLine(3,-2,9,3,pen);
                c.drawLine(-10,-4,-10,7,pen);c.drawLine(-10,7,-8,9,pen);c.drawLine(-8,9,5,9,pen);break;
            case "hdr":
                c.drawCircle(0,0,7,pen);c.drawArc(-7,-7,7,7,90,180,false,pen);
                pen.setStyle(Paint.Style.FILL);c.drawArc(-7,-7,7,7,-90,180,true,pen);
                pen.setStyle(Paint.Style.STROKE);
                for(int i=0;i<8;i++){c.drawLine(0,-10,0,-11,pen);c.rotate(45);}break;
            case "arrow":
                c.drawLine(-2,-5,3,0,pen);c.drawLine(3,0,-2,5,pen);break;
            case "sync":
                for(int j=0;j<2;j++){c.drawArc(-8,-8,8,8,198,138,false,pen);c.drawLine(7,-3,8,-8,pen);c.drawLine(7,-3,2,-4,pen);c.rotate(180);}break;
            case "check":
                c.drawLine(-7,0,-2,5,pen);c.drawLine(-2,5,7,-5,pen);break;
            default:
                c.drawCircle(0,0,9,pen);c.drawLine(0,-1,0,4,pen);c.drawPoint(0,-5,pen);
        }
        c.restore();
    }
}
