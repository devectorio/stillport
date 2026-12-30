package dev.stillport;

import android.content.res.ColorStateList;
import android.view.*;
import android.widget.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Future;
import static dev.stillport.Main.*;

/** Every suggestion is unselected. Choosing a reference is a human decision. */
final class GpsReview {
    static void start(Home h){
        Main a=h.a;
        Home.Sheet wait=h.new Sheet("Looking for GPS gaps","Checking capture times in your Stillport imports. This stays on your phone.");
        GpsRepair scan=new GpsRepair(a.album);
        wait.show();
        Future<?> task=a.worker.submit(()->{
            boolean failed=false;
            try{scan.scan();}catch(Exception unavailable){failed=true;}
            boolean error=failed;
            a.ui.post(()->{
                if(a.isDestroyed()||a.isFinishing()||!wait.dialog.isShowing())return;
                wait.dialog.dismiss();
                if(error){h.toast("Couldn’t read your Stillport photos.");return;}
                review(h,scan,0);
            });
        });
        wait.dialog.setOnCancelListener(d->task.cancel(true));
    }
    static void review(Home h,GpsRepair scan,int first){
        Main a=h.a;
        int count=scan.matches.size();
        if(count==0){
            Home.Sheet none=h.new Sheet("No matches yet",
                (scan.missing>0?scan.missing+" without GPS. ":"")+(scan.already>0?scan.already+" tagged copies already saved. ":"")+
                "A suggested location needs a GPS-tagged original from the same camera up to a minute later. Import both pictures first."+
                (scan.skipped>0?"\n\n"+scan.skipped+" estimated or unsupported files skipped.":"")+
                "\n\nStillport never uses your current location to fill an old gap.");
            none.add("Done",true,()->{});none.show();return;
        }
        Home.Sheet sheet=h.new Sheet("Review missing GPS",
            "Select photos taken in the same place as the GPS photo shown below each one. Times come from the camera.");
        List<GpsRepair.Match> selected=new ArrayList<>();
        int end=Math.min(first+6,count);
        Button next=a.button(sheet.body,"Select photos",true,()->{
            if(selected.isEmpty())return;
            sheet.dialog.dismiss();confirm(h,scan,selected,first);
        });
        sheet.body.removeView(next);
        next.setEnabled(false);next.setAlpha(.5f);
        DateTimeFormatter date=DateTimeFormatter.ofPattern("d MMM yyyy",Locale.getDefault());
        DateTimeFormatter clock=DateTimeFormatter.ofPattern("HH:mm:ss",Locale.getDefault());
        String group="";
        for(int i=first;i<end;i++){
            GpsRepair.Match pair=scan.matches.get(i);
            String day=date.format(pair.image.stamp.time);
            if(!day.equals(group)){a.label(sheet.body,day,14,mint,16);group=day;}
            CheckBox option=a.add(sheet.body,new CheckBox(a),6,ViewGroup.LayoutParams.WRAP_CONTENT);
            option.setMinHeight(h.dp(50));option.setTextSize(15);option.setTextColor(white);
            option.setButtonTintList(ColorStateList.valueOf(mint));
            option.setText(clock.format(pair.image.stamp.time)+"    "+pair.image.name);
            option.setOnCheckedChangeListener((v,yes)->{
                if(yes)selected.add(pair);else selected.remove(pair);
                next.setEnabled(!selected.isEmpty());next.setAlpha(selected.isEmpty()?.5f:1);
                next.setText(selected.isEmpty()?"Select photos":"Review "+selected.size()+" selected");
            });
            TextView label=a.label(sheet.body,"GPS from "+pair.ref.name+"  ·  "+pair.delay+" s later",13,gray,0);
            label.setPadding(h.dp(31),0,0,h.dp(11));h.divider(sheet.body);
        }
        sheet.body.addView(next);
        if(end<count)sheet.add("More photos",false,()->review(h,scan,end));
        if(first>0)sheet.add("Previous photos",false,()->review(h,scan,first-6));
        sheet.add("Cancel",false,()->{});sheet.show();
    }
    static void confirm(Home h,GpsRepair scan,List<GpsRepair.Match> selected,int page){
        int n=selected.size();
        Home.Sheet s=h.new Sheet(n==1?"Save one tagged copy?":"Save "+n+" tagged copies?",
            "Confirm these were taken together in the same place. The later location is approximate.\n\n"+
            "Copies go to Pictures/Lumix GPS at full resolution. Your originals stay unchanged. Sharing or backing up a copy can reveal its location.");
        s.add(n==1?"Save tagged copy":"Save tagged copies",true,()->save(h,scan,selected));
        s.add("Back to photos",false,()->review(h,scan,page));s.show();
    }
    static void save(Home h,GpsRepair scan,List<GpsRepair.Match> selected){
        Main a=h.a;
        Home.Sheet busy=h.new Sheet("Saving copies","Keeping the original image data and capture time.");
        busy.dialog.setCancelable(false);busy.show();
        a.worker.execute(()->{
            int made=0;
            for(GpsRepair.Match p:selected){
                if(Thread.currentThread().isInterrupted())return;
                try{scan.copy(p);made++;}catch(Exception skip){}
            }
            int saved=made,skipped=selected.size()-made;
            a.ui.post(()->{
                if(a.isDestroyed()||a.isFinishing())return;
                busy.dialog.dismiss();
                Home.Sheet s=h.new Sheet(saved==0?"No copies saved":saved==1?"Tagged copy saved":saved+" tagged copies saved",
                    (saved>0?"Find approximate copies in Pictures/Lumix GPS. This folder has its own backup setting.\n\n":"")+
                    (skipped>0?skipped+" skipped. A file changed or could not be verified. ":"")+"Your originals are unchanged.");
                s.add("Done",true,()->{});s.show();
            });
        });
    }
}
