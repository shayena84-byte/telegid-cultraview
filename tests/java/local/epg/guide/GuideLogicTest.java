package local.epg.guide;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Runs only pure/reflection paths on a host JDK, without creating an Android activity. */
public final class GuideLogicTest {
    public static final class Channel {
        public Object proNum, proFre, progId;
        Channel(Object n, Object f, Object i) { proNum=n; proFre=f; progId=i; }
    }
    public static final class Event {
        public Object startTime, endTime;
        Event(Object s,Object e) { startTime=s; endTime=e; }
    }
    public static final class Tuner {
        Channel current;
        int writes;
        Tuner(Channel c) { current=c; }
        public Channel getCurrentProgram() { return current; }
        public boolean selectProgram(Channel c) { current=c; writes++; return true; }
    }
    private static void check(boolean ok, String message) {
        if(!ok)throw new AssertionError(message);
    }
    private static Method method(String name,Class<?>...types) throws Exception {
        Method m=Guide.class.getDeclaredMethod(name,types);
        m.setAccessible(true);
        return m;
    }
    public static void main(String[] args) throws Exception {
        Channel a=new Channel(0,600,1), b=new Channel(2,700,2), duplicate=new Channel(0,600,1);
        check(Guide.key(null).isEmpty(),"null channel");
        check(Guide.key(new Object()).isEmpty(),"absent fields");
        check(Guide.key(new Channel("a/b",600,1)).isEmpty(),"ambiguous separator");
        check(Guide.key(a).equals("0/600/1"),"valid zero number");
        Method channels=method("uniqueChannels",List.class);
        check(((List<?>)channels.invoke(null,Collections.emptyList())).isEmpty(),"empty channel list");
        check(((List<?>)channels.invoke(null,Arrays.asList(null,null))).isEmpty(),"null channel list entries");
        List<?> filtered=(List<?>)channels.invoke(null,Arrays.asList(a,duplicate,b,a));
        check(filtered.size()==1 && filtered.get(0)==b,"ambiguous duplicate channel omitted");
        Method seconds=method("seconds",Object.class,String.class);
        for(Object invalid:Arrays.asList(null,"100",Double.NaN,Double.POSITIVE_INFINITY,1.5,-1,Long.MAX_VALUE))
            check(((Long)seconds.invoke(null,new Event(invalid,20),"startTime"))==0L,"invalid EPG time");
        check(((Long)seconds.invoke(null,new Event(123L,456L),"startTime"))==123L,"valid EPG time");
        Method initial=method("initialPosition",List.class,long.class);
        List<Event> entries=Arrays.asList(new Event(10,20),new Event(30,40));
        long[] times={5,15,25,35,50}; int[] indexes={0,0,1,1,1};
        for(int i=0;i<times.length;i++)check(((Integer)initial.invoke(null,entries,times[i]))==indexes[i],"EPG position");
        Tuner tuner=new Tuner(a);
        Guide.tune(Tuner.class,tuner,a);
        check(tuner.writes==0,"already tuned: no write");
        // The real tune uses android.util.Log only when it sends a vendor write;
        // android.jar is a stub on a host JVM, so no actual write path is tested here.
        try { Guide.tune(Tuner.class,tuner,new Channel(null,2,3)); throw new AssertionError("invalid tune accepted"); }
        catch(IllegalArgumentException expected) { check(tuner.writes==0,"invalid tune wrote to tuner"); }
        System.out.println("Guide host logic checks OK (no Android runtime or TV)");
    }
}
