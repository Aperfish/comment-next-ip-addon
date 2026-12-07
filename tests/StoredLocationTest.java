package io.github.commentipaddon;

import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.commentipaddon.internal.widget.iplocation.SplitIpEngine;
import java.util.*;
import java.util.function.*;
import org.springframework.dao.OptimisticLockingFailureException;
import run.halo.app.core.extension.content.*;
import run.halo.app.extension.*;

public final class StoredLocationTest {
    private static final String LOC = StoredLocationUpdater.LOCATION;
    private static final String REV = StoredLocationUpdater.REVISION;
    private static int assertions;
    private static class MemoryClient implements ExtensionClient {
        AbstractExtension value;
        int updates;
        boolean conflict;
        MemoryClient(AbstractExtension value) { this.value=value; }
        public <E extends Extension> Optional<E> fetch(Class<E> cls, String name) {
            return Optional.ofNullable(value).filter(cls::isInstance).map(cls::cast);
        }
        public <E extends Extension> void update(E value) {
            if (conflict) {
                conflict=false;
                throw new OptimisticLockingFailureException("race");
            }
            updates++;
            this.value=(AbstractExtension)value;
        }
        public <E extends Extension> ListResult<E> list(Class<E> cls, Predicate<E> p, Comparator<E> c,int page,int size) { throw new UnsupportedOperationException(); }
    }
    private static void check(boolean value,String message) {
        assertions++;
        if (!value) throw new AssertionError(message);
    }
    private static Comment comment(String location) {
        var c=new Comment();
        c.setMetadata(new Metadata());
        c.getMetadata().setName("test");
        var a=new HashMap<String,String>();
        a.put("keep","yes");
        if(location!=null) a.put(LOC,location);
        c.getMetadata().setAnnotations(a);
        var spec=new Comment.CommentSpec();
        spec.setIpAddress("8.8.8.8");
        c.setSpec(spec);
        return c;
    }
    private static StoredLocationUpdater.Outcome record(MemoryClient mem, String rev, String label, boolean online) {
        return StoredLocationUpdater.record(mem,Comment.class,"test",Comment::getSpec,rev,
            ip -> new SplitIpEngine.Resolution(label,online));
    }
    public static void main(String[] args) throws Exception {
        var c=comment("台湾"); var mem=new MemoryClient(c);
        check(record(mem,"1","台湾·新北·板桥区",true)==StoredLocationUpdater.Outcome.SAVED,"old coarse annotation upgraded");
        check("台湾·新北·板桥区".equals(c.getMetadata().getAnnotations().get(LOC)),"native annotation updated");
        check("yes".equals(c.getMetadata().getAnnotations().get("keep")),"other annotations preserved");
        check("1".equals(c.getMetadata().getAnnotations().get(REV)),"persist marker");
        check(StoredLocationUpdater.record(mem,Comment.class,"test",Comment::getSpec,"1",ip->{throw new AssertionError("must not query marked record");})==StoredLocationUpdater.Outcome.SKIPPED,"same revision skip");
        check(record(mem,"2","台湾",false)==StoredLocationUpdater.Outcome.UNRESOLVED,"fallback not saved");
        check("台湾·新北·板桥区".equals(c.getMetadata().getAnnotations().get(LOC)),"no precision loss");
        check(record(mem,"2","台湾",true)==StoredLocationUpdater.Outcome.UNRESOLVED,"online country-only not saved over known city");
        check(record(mem,"2","台湾·新北",true)==StoredLocationUpdater.Outcome.SAVED,"new batch can remove district");
        check("2".equals(c.getMetadata().getAnnotations().get(REV)),"marker updated");
        mem=new MemoryClient(comment("台湾"));
        check(record(mem,"1","台湾·台北",false)==StoredLocationUpdater.Outcome.UNRESOLVED,"offline city refinement remains retryable");
        check("台湾·台北".equals(mem.value.getMetadata().getAnnotations().get(LOC)),"offline city refinement");
        check(!mem.value.getMetadata().getAnnotations().containsKey(REV),"no success marker");
        mem=new MemoryClient(comment(null));
        check(record(mem,"1","美国",false)==StoredLocationUpdater.Outcome.UNRESOLVED,"empty location fallback");
        check("美国".equals(mem.value.getMetadata().getAnnotations().get(LOC)),"offline result stored for empty location");
        var changed=comment("美国"); mem=new MemoryClient(changed);
        check(StoredLocationUpdater.record(mem,Comment.class,"test",Comment::getSpec,"1",ip->{
            changed.getSpec().setIpAddress("1.1.1.1");return new SplitIpEngine.Resolution("美国·加州",true);
        })==StoredLocationUpdater.Outcome.SKIPPED,"changed IP cannot receive stale result");
        check(mem.updates==0,"no stale write");
        c=comment("美国");mem=new MemoryClient(c);
        check(record(mem,"1","8.8.8.8",true)==StoredLocationUpdater.Outcome.UNRESOLVED,"IP string cannot be public label");
        var reply=new Reply();reply.setMetadata(new Metadata());reply.getMetadata().setName("r");
        var spec=new Reply.ReplySpec();spec.setIpAddress("2001:4860:4860::8888");reply.setSpec(spec);
        mem=new MemoryClient(reply);
        check(StoredLocationUpdater.record(mem,Reply.class,"r",Reply::getSpec,"1",
            ip->new SplitIpEngine.Resolution("美国·加利福尼亚州·洛杉矶",true))==StoredLocationUpdater.Outcome.SAVED,"IPv6 reply");
        check("美国·加利福尼亚州·洛杉矶".equals(reply.getMetadata().getAnnotations().get(LOC)),"reply native annotation");
        var json=new ObjectMapper();
        check(!StoredLocationUpdater.revision(json.readTree("{}")).equals(StoredLocationUpdater.revision(json.createObjectNode().put("historyRebuildBatch",1))),"batch identity");
        check(!StoredLocationUpdater.revision(json.readTree("{}")).equals(StoredLocationUpdater.revision(json.createObjectNode().put("domesticDistrictEnabled",true))),"district identity");
        var engine=new SplitIpEngine(ip->"美国|0|加利福尼亚州|洛杉矶|0");
        var opts=new SplitIpEngine.Options(true,"https://example.com/{ip}","https://example.com/{ip}",1,500,true);
        var failed=engine.resolveWithSource("8.8.8.8",opts,(ip,t,d)->"");
        check(!failed.online() && !failed.location().isEmpty(),"fallback source");
        check(!engine.resolveWithSource("8.8.8.8",opts,(ip,t,d)->{throw new AssertionError("cache");}).online(),"cached fallback stays fallback");
        var online=engine.resolveWithSource("1.1.1.1",opts,(ip,t,d)->"美国·加州·洛杉矶");
        check(online.online(),"online source");
        check(engine.resolveWithSource("1.1.1.1",opts,(ip,t,d)->{throw new AssertionError("cache");}).online(),"cached online source");
        if(args.length>0 && args[0].equals("modern")) {
            check(AddonLifecycle.supportsStoredLocations(StoredLocationTest.class.getClassLoader()),"actual upstream modern contract discovered");
            var clazz=Class.forName("com.xhhao.comment.widget.iplocation.CommentNextIpLocationAnnotation");
            var read=clazz.getMethod("read",MetadataOperator.class);
            check("美国·加利福尼亚州·洛杉矶".equals(read.invoke(null,reply.getMetadata())),"actual upstream mapper reads addon annotation");
            check("台湾·新北·板桥区".equals(read.invoke(null,comment("台湾·新北·板桥区").getMetadata())),"actual upstream reads Taiwan district");
            var updater = new StoredLocationUpdater(mem, null);
            var builderType = run.halo.app.extension.controller.ControllerBuilder.class;
            var builderCtor = builderType.getConstructor(run.halo.app.extension.controller.Reconciler.class, ExtensionClient.class);
            for (run.halo.app.extension.controller.Reconciler<?> reconciler : List.of(
                    new StoredCommentReconciler(updater), new StoredReplyReconciler(updater),
                    new StoredHistoryReconciler(mem,updater))) {
                check(reconciler.setupWith(builderCtor.newInstance(reconciler,mem))!=null,"real Halo controller registration");
            }
            var hostConfigType=Class.forName("com.xhhao.comment.widget.SettingConfigGetter$IpLocationConfig");
            Object hostConfig=hostConfigType.getConstructor().newInstance();
            var enable=hostConfigType.getMethod("setEnabled",boolean.class);
            enable.invoke(hostConfig,true);
            try(var resolver=new io.github.commentipaddon.internal.widget.iplocation.AddonResolver(null,
                    ip->reactor.core.publisher.Mono.just(""),()->reactor.core.publisher.Mono.just(hostConfig))) {
                var result=resolver.resolveStored("114.114.114.114",json.createObjectNode()).block(java.time.Duration.ofSeconds(15));
                check(result!=null && !result.location().isEmpty() && !result.online(),"actual Reactor resolver uses bundled offline DB");
                enable.invoke(hostConfig,false);
                check(resolver.resolveStored("114.114.114.114",json.createObjectNode()).block(java.time.Duration.ofSeconds(15))==null,"actual host off disables stored lookup");
            }
        } else check(!AddonLifecycle.supportsStoredLocations(StoredLocationTest.class.getClassLoader()),"legacy detection");
        System.out.println("PASS "+assertions+" stored-location tests ("+(args.length==0?"legacy fixture":args[0])+")");
    }
}
