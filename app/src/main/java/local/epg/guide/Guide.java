package local.epg.guide;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import java.lang.ref.WeakReference;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;
import android.text.TextUtils;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import java.util.*;
import java.util.concurrent.*;
import java.text.SimpleDateFormat;

public final class Guide extends Activity {
    private static final String TAG = "LocalGuide";
    private static final int WHITE=0xfff4f8fe, MUTE=0xffb2c5d8, MINT=0xff72e6cc, DARK=0xff082132;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat time = new SimpleDateFormat("HH:mm",Locale.US);
    private final SimpleDateFormat date = new SimpleDateFormat("EEEE, d MMMM",new Locale("ru","RU"));
    private Object tuner;
    private Class<?> api;
    private List<?> channels = Collections.emptyList(), events = Collections.emptyList();
    private int index, pos, revision, active=-1;
    private boolean inSchedule, tuning, ready;
    private float unit;
    private TextView status, clock, heading, detail, hint;
    private LinearLayout left, right;
    private final Runnable lookup = this::loadEvents;

    private int px(int n) { return Math.round(n*unit); }
    private static Object field(Object obj,String name) throws Exception {
        return obj.getClass().getField(name).get(obj);
    }
    private static String label(Object obj,String name) {
        try {
            Object value=field(obj,name);
            return value==null ? "" : value.toString().trim();
        } catch(Exception e) { return ""; }
    }
    static String key(Object ch) {
        return label(ch,"proNum")+"/"+label(ch,"proFre")+"/"+label(ch,"progId");
    }
    private static long seconds(Object item,String name) {
        Object value;
        try { value=field(item,name); } catch(Exception e) { return 0; }
        return value instanceof Number ? ((Number)value).longValue() : 0;
    }
    private String hh(long sec) { return time.format(new Date(sec*1000L)); }
    private String title(Object event) {
        String name=label(event,"eventName");
        if(name.isEmpty())name=label(event,"shortEventText");
        if(name.isEmpty())name=label(event,"extendedEventText");
        return name.isEmpty()?"Без названия":name.split("[\\r\\n]",2)[0];
    }
    private Object current() throws Exception { return api.getMethod("getCurrentProgram").invoke(tuner); }
    private static WeakReference<Guide> open = new WeakReference<>(null);
    private AlertDialog question;
    static void returnToTv(Context context) {
        new Handler(Looper.getMainLooper()).post(()->{
            Guide guide=open.get();
            if(guide!=null && !guide.isDestroyed())guide.finish();
            Intent live=new Intent().setClassName("com.cultraview.livetv","com.cultraview.livetv.MainActivity");
            live.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_SINGLE_TOP);
            try { context.startActivity(live); }
            catch(RuntimeException e) { Log.e(TAG,"Live TV",e); }
        });
    }
    static void tune(Class<?> api,Object tuner,Object chosen) throws Exception {
        Object before=api.getMethod("getCurrentProgram").invoke(tuner);
        if(!key(before).equals(key(chosen))) {
            Object result=api.getMethod("selectProgram",chosen.getClass()).invoke(tuner,chosen);
            Log.i(TAG,"tune from="+key(before)+" to="+key(chosen)+" result="+result);
            for(int n=0;n<12;n++){
                if(key(api.getMethod("getCurrentProgram").invoke(tuner)).equals(key(chosen)))return;
                Thread.sleep(150);
            }
            if(!key(api.getMethod("getCurrentProgram").invoke(tuner)).equals(key(chosen)))
                throw new IllegalStateException("Channel not selected");
        }
    }
    private LinearLayout box(LinearLayout parent,int direction,int width,int height,float weight) {
        LinearLayout b=new LinearLayout(this);
        b.setOrientation(direction);
        if(parent!=null)parent.addView(b,new LinearLayout.LayoutParams(width,height,weight));
        return b;
    }
    private TextView line(LinearLayout parent,String value,int size,int color,int width,int height,float weight) {
        TextView t=new TextView(this);
        t.setText(value);
        t.setTextSize(TypedValue.COMPLEX_UNIT_PX,px(size));
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setSingleLine(true);
        t.setEllipsize(TextUtils.TruncateAt.END);
        parent.addView(t,new LinearLayout.LayoutParams(width,height,weight));
        return t;
    }
    private void layout() {
        unit=getResources().getDisplayMetrics().widthPixels/1920f;
        LinearLayout root=box(null,1,-1,-1,0);
        root.setBackgroundColor(0xcf071320);
        root.setPadding(px(74),px(42),px(74),px(36));
        LinearLayout top=box(root,0,-1,px(90),0);
        line(top,"Телегид",47,WHITE,0,-1,38).setTypeface(Typeface.DEFAULT_BOLD);
        status=line(top,"Читаю список каналов…",29,MINT,0,-1,44);
        clock=line(top,"",30,WHITE,0,-1,18);
        clock.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        LinearLayout titles=box(root,0,-1,px(70),0);
        line(titles,"КАНАЛЫ",23,MUTE,0,-1,38);
        heading=line(titles,"Программа передач",29,WHITE,0,-1,62);
        LinearLayout body=box(root,0,-1,0,1);
        left=box(body,1,0,-1,38);
        left.setPadding(0,0,px(32),0);
        right=box(body,1,0,-1,62);
        detail=line(root,"",26,MUTE,-1,px(188),0);
        detail.setSingleLine(false);
        detail.setMaxLines(5);
        detail.setEllipsize(TextUtils.TruncateAt.END);
        hint=line(root,"Назад   Закрыть",26,WHITE,-1,px(60),0);
        setContentView(root);
    }
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        open=new WeakReference<>(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        layout();
        worker.execute(()->{
            try {
                api=Class.forName("android.cultraview.tv.CtvChannel");
                tuner=api.getMethod("getInstance").invoke(null);
                Object ch=current();
                List<?> all=(List<?>)api.getMethod("getProgramList").invoke(tuner);
                if(all==null||all.isEmpty())throw new IllegalStateException("Empty channel list");
                List<Object> list=new ArrayList<>();
                for(Object item:all) if(item!=null)list.add(item);
                int found=-1;
                for(int i=0;i<list.size();i++)if(key(list.get(i)).equals(key(ch))) {found=i;break;}
                final int initial=found;
                Log.i(TAG,"open active="+key(ch)+" count="+list.size());
                ui.post(()->{
                    if(isFinishing()||isDestroyed())return;
                    channels=list;
                    active=initial;
                    index=Math.max(0,active);
                    ready=true;
                    browse();
                });
            } catch(Exception | LinkageError e) {
                Log.e(TAG,"Channels",e);
                ui.post(()->status.setText("Не удалось прочитать каналы. Откройте Live TV."));
            }
        });
    }
    private void browse() {
        revision++;
        pos=0;
        events=Collections.emptyList();
        inSchedule=false;
        ui.removeCallbacks(lookup);
        render("Загружаю программу…");
        ui.postDelayed(lookup,140);
    }
    private void loadEvents() {
        final int token=revision;
        Object channel=channels.get(index);
        worker.execute(()->{
            try {
                List<?> data=(List<?>)api.getMethod("getProgramEventList",channel.getClass(),int.class)
                    .invoke(tuner,channel,0);
                List<Object> entries=new ArrayList<>();
                if(data!=null)for(Object e:data)if(e!=null)entries.add(e);
                entries.sort(Comparator.comparingLong(e->seconds(e,"startTime")));
                Log.i(TAG,"browse="+key(channel)+" events="+entries.size()+" active="+key(current()));
                ui.post(()->{
                    if(token!=revision||isFinishing()||isDestroyed())return;
                    events=entries;
                    pos=0;
                    long now=System.currentTimeMillis()/1000;
                    while(pos+1<events.size() && seconds(events.get(pos+1),"startTime")<=now)pos++;
                    render("Расписание пока недоступно");
                });
            } catch(Exception e) {
                Log.e(TAG,"EPG",e);
                ui.post(()->{if(token==revision)render("Ошибка чтения расписания");});
            }
        });
    }
    private LinearLayout row(LinearLayout list, int bg) {
        LinearLayout r=box(list,0,-1,0,1);
        r.setPadding(px(18),0,px(14),0);
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(bg);
        shape.setCornerRadius(px(12));
        r.setBackground(shape);
        ((LinearLayout.LayoutParams)r.getLayoutParams()).bottomMargin=px(5);
        return r;
    }
    private void render(String message) {
        left.removeAllViews();
        right.removeAllViews();
        long now=System.currentTimeMillis()/1000;
        clock.setText(hh(now));
        status.setText(active<0?"Прямой эфир":"В эфире   "+label(channels.get(active),"proNum")+"   "+label(channels.get(active),"proName"));
        heading.setText(label(channels.get(index),"proName")+"    ·    "+date.format(new Date()));
        int start=Math.max(0,Math.min(index-4,channels.size()-9));
        int begin=Math.max(0,Math.min(pos-2,events.size()-9));
        for(int i=0;i<9;i++){
            int n=start+i;
            boolean selected=n==index,focus=selected&&!inSchedule;
            LinearLayout a=row(left,focus?MINT:selected?0xff25506a:0xb513283b);
            if(n<channels.size()){
                Object c=channels.get(n);
                line(a,label(c,"proNum"),27,focus?DARK:MUTE,px(85),-1,0);
                line(a,label(c,"proName"),30,focus?DARK:WHITE,0,-1,1);
                if(n==active)line(a,"▶",24,focus?DARK:MINT,px(37),-1,0);
            }
            int j=begin+i;
            boolean hi=inSchedule&&j==pos;
            LinearLayout r=row(right,hi?MINT:j==pos?0xe2234058:0xb513283b);
            if(j<events.size()){
                Object e=events.get(j);
                long from=seconds(e,"startTime"),to=seconds(e,"endTime");
                boolean live=from<=now && now<to;
                line(r,hh(from)+" – "+hh(to),26,hi?DARK:live?MINT:MUTE,px(206),-1,0);
                line(r,title(e),30,hi?DARK:WHITE,0,-1,1);
                if(from>now && key(channels.get(index)).equals(ProgramAlarm.channel(this,from)))
                    line(r,"Таймер",23,hi?DARK:MINT,px(112),-1,0);
                else if(live)line(r,"Сейчас",23,hi?DARK:MINT,px(105),-1,0);
            }else if(i==0)line(r,message,29,MUTE,0,-1,1);
        }
        String desc="";
        if(!events.isEmpty()){
            Object event=events.get(pos);
            String brief=label(event,"shortEventText"), full=label(event,"extendedEventText");
            desc=brief;
            if(!full.isEmpty()&&!brief.contains(full))desc=full.contains(brief)?full:brief+"  "+full;
            if(desc.isEmpty())desc=title(event);
            desc=desc.replaceAll("\\s+"," ").trim();
        }
        detail.setText(desc);
        String action="Смотреть канал "+label(channels.get(index),"proNum");
        if(inSchedule&&!events.isEmpty()){
            long at=seconds(events.get(pos),"startTime");
            if(at>now)action=key(channels.get(index)).equals(ProgramAlarm.channel(this,at))?"Отменить таймер":"Запланировать";
            else if(seconds(events.get(pos),"endTime")<=now)action="Передача завершилась";
        }
        hint.setText((inSchedule?"↑ ↓   Передачи       ←   Каналы":"↑ ↓   Каналы       →   Передачи")
            +"       OK   "+action+"       Назад   Закрыть");
    }
    private void askTimer(Object event,long start) {
        Object chosen=channels.get(index);
        String id=key(chosen);
        String prior=ProgramAlarm.channel(this,start);
        boolean cancel=id.equals(prior);
        String info=label(chosen,"proNum")+"   "+label(chosen,"proName")+"    ·    "+
            new SimpleDateFormat("d MMMM, HH:mm",new Locale("ru","RU")).format(new Date(start*1000L))
            +"\n"+title(event);
        if(!prior.isEmpty()&&!cancel)info+="\n\nТаймер канала "+prior.split("/")[0]+" на это время будет заменён.";
        question=new AlertDialog.Builder(this,android.R.style.Theme_Material_Dialog_Alert)
            .setTitle(cancel?"Отменить включение этой передачи?":"Запланировать включение этой передачи?")
            .setMessage(info)
            .setNegativeButton(cancel?"Оставить":"Отмена",null)
            .setPositiveButton(cancel?"Отменить таймер":"Запланировать",(dialog,which)->{
                boolean ok=ProgramAlarm.save(this,start,cancel?"":id);
                render("");
                String msg=ok?(cancel?"Таймер отменён":"Канал "+label(chosen,"proNum")+" включится в "+hh(start))
                    :"Не удалось сохранить таймер. Проверьте время начала.";
                Toast.makeText(this,msg,Toast.LENGTH_SHORT).show();
            }).create();
        question.setOnDismissListener(d->question=null);
        question.show();
        question.getButton(AlertDialog.BUTTON_POSITIVE).requestFocus();
    }
    private void confirm() {
        if(tuning)return;
        if(inSchedule&&!events.isEmpty()){
            Object e=events.get(pos);
            long at=seconds(e,"startTime"), now=System.currentTimeMillis()/1000L;
            if(at>now){askTimer(e,at);return;}
            if(seconds(e,"endTime")<=now){hint.setText("Передача завершилась. Выберите текущую или будущую передачу.");return;}
        }
        tuning=true;
        revision++;
        ui.removeCallbacks(lookup);
        Object chosen=channels.get(index);
        hint.setText("Включаю канал "+label(chosen,"proNum")+"…");
        worker.execute(()->{
            try {
                tune(api,tuner,chosen);
                Object after=current();
                Log.i(TAG,"confirmed active="+key(after));
                if(!key(after).equals(key(chosen)))throw new IllegalStateException("Channel not selected");
                ui.post(this::finish);
            } catch(Exception e) {
                Log.e(TAG,"Tune",e);
                ui.post(()->{tuning=false;hint.setText("Не удалось переключить канал. Назад   Закрыть");});
            }
        });
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        int k=event.getKeyCode();
        if(k==KeyEvent.KEYCODE_BACK || k==KeyEvent.KEYCODE_GUIDE){
            if(event.getAction()==KeyEvent.ACTION_DOWN&&!tuning)finish();
            return true;
        }
        if(k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_DPAD_DOWN||
           k==KeyEvent.KEYCODE_DPAD_RIGHT||k==KeyEvent.KEYCODE_DPAD_LEFT||
           k==KeyEvent.KEYCODE_DPAD_CENTER||k==KeyEvent.KEYCODE_ENTER||k==KeyEvent.KEYCODE_NUMPAD_ENTER){
            if(!ready||tuning||event.getAction()!=KeyEvent.ACTION_DOWN)return true;
            if(k==KeyEvent.KEYCODE_DPAD_UP||k==KeyEvent.KEYCODE_DPAD_DOWN){
                int delta=k==KeyEvent.KEYCODE_DPAD_UP?-1:1;
                if(inSchedule){
                    pos=Math.max(0,Math.min(pos+delta,events.size()-1));
                    render("");
                }else{
                    index=Math.floorMod(index+delta,channels.size());
                    browse();
                }
            }else if(k==KeyEvent.KEYCODE_DPAD_LEFT||k==KeyEvent.KEYCODE_DPAD_RIGHT){
                if(!events.isEmpty()){
                    inSchedule=k==KeyEvent.KEYCODE_DPAD_RIGHT;
                    render("");
                }
            }else if(event.getRepeatCount()==0)confirm();
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
    @Override protected void onDestroy(){
        if(open.get()==this)open.clear();
        if(question!=null)question.dismiss();
        revision++;
        ui.removeCallbacksAndMessages(null);
        worker.shutdownNow();
        super.onDestroy();
    }
}
