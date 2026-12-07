package io.github.commentipaddon;
import java.lang.reflect.*;
import java.util.function.Function;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.*;
import org.pf4j.PluginManager;
import org.pf4j.PluginWrapper;
import com.xhhao.comment.widget.iplocation.AddonResolver;
import com.xhhao.comment.widget.iplocation.SplitIpEngine;
import com.fasterxml.jackson.databind.JsonNode;

@Component
public final class AddonLifecycle implements InitializingBean,DisposableBean {
    private final PluginManager manager;
    private final ReactiveSettingFetcher settings;
    private Object mapper,original,installed;
    private Field field;
    private volatile AddonResolver resolver;
    private volatile boolean storedMode;
    public AddonLifecycle(PluginWrapper pluginWrapper,ReactiveSettingFetcher settings){this.manager=pluginWrapper.getPluginManager();this.settings=settings;}
    public synchronized void afterPropertiesSet() throws Exception {
        var dependency=manager.getPlugin("PluginCommentNext");
        if(dependency==null)throw new IllegalStateException("Install and start original PluginCommentNext first");
        var context=((SpringPlugin)dependency.getPlugin()).getApplicationContext();
        if (supportsStoredLocations(dependency.getPluginClassLoader())) {
            Class<?> getterType=Class.forName("com.xhhao.comment.widget.SettingConfigGetter",false,dependency.getPluginClassLoader());
            Object getter=context.getBean(getterType);
            Method getConfig=getterType.getMethod("getIpLocationConfig");
            resolver=new AddonResolver(settings, ip->Mono.just(""), ()->{
                try{return (Mono<?>)getConfig.invoke(getter);}catch(Exception e){return Mono.empty();}
            });
            storedMode=true;
            System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,"Comment IP addon using stored annotation compatibility mode");
            return;
        }
        Class<?> mapperClass=Class.forName("com.xhhao.comment.widget.comment.CommentNextCommentMapper",false,dependency.getPluginClassLoader());
        mapper=context.getBean(mapperClass);
        field=mapperClass.getDeclaredField("ipLocationService");field.setAccessible(true);original=field.get(mapper);
        Method resolve=original.getClass().getMethod("resolve",String.class);
        Field getterField=original.getClass().getDeclaredField("settingConfigGetter");getterField.setAccessible(true);
        Object getter=getterField.get(original);
        Method getConfig=getterField.getType().getMethod("getIpLocationConfig");
        Function<String,Mono<String>> fallback=ip->{try{return (Mono<String>)resolve.invoke(original,ip);}catch(Exception e){return Mono.just("");}};
        resolver=new AddonResolver(settings, fallback, ()->{
            try{return (Mono<?>)getConfig.invoke(getter);}catch(Exception e){return Mono.just(new Object());}
        });
        try {
            installed=new HostIpService(resolver::resolve);
            field.set(mapper,installed);
            if(field.get(mapper)!=installed)throw new IllegalStateException("Failed to attach IP addon");
        } catch (Exception | LinkageError failure) {
            try { destroy(); } catch (Exception cleanup) { failure.addSuppressed(cleanup); }
            throw failure;
        }
        System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,"Comment IP addon attached to PluginCommentNext");
    }
    public static boolean supportsStoredLocations(ClassLoader loader) throws ReflectiveOperationException {
        Class<?> annotation;
        try {
            annotation=Class.forName("com.xhhao.comment.widget.iplocation.CommentNextIpLocationAnnotation",false,loader);
        } catch (ClassNotFoundException legacy) { return false; }
        return "commentnext.xhhao.com/ip-location".equals(annotation.getField("NAME").get(null));
    }
    public boolean usesStoredLocations() { return storedMode && resolver!=null; }
    public Mono<SplitIpEngine.Resolution> resolveStored(String ip,JsonNode config) {
        AddonResolver active=resolver;
        return active!=null && storedMode ? active.resolveStored(ip,config):Mono.empty();
    }
    public Mono<String> resolveVisitor(java.net.InetAddress peer, String forwardedIp) {
        AddonResolver active = resolver;
        return active == null ? Mono.just("") : active.resolveVisitor(peer, forwardedIp);
    }
    public synchronized void destroy() throws Exception {
        try {
            if(field!=null && mapper!=null && installed!=null && field.get(mapper)==installed)field.set(mapper,original);
        } finally {
            AddonResolver active=resolver;
            storedMode=false;resolver=null;installed=null;mapper=null;original=null;field=null;
            if(active!=null)active.close();
        }
    }
}


