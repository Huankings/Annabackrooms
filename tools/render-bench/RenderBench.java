package annina.bench;

import annina.compat.modmenu.ConfigStuff;
import foundry.veil.platform.VeilEventPlatform;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.world.*;
import net.minecraft.world.gen.*;
import net.minecraft.world.level.LevelInfo;
import org.lwjgl.opengl.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static org.lwjgl.opengl.GL33C.*;

public final class RenderBench implements ClientModInitializer {
    record Scene(String key,double x,double y,double z,float yaw,float pitch) {
        String dim(){return switch(key){case "inf_grass" -> "infinite_field";case "level0_pan" -> "level0";default -> key;};}
    }
    private static final Scene[] scenes={
        new Scene("level0",1.5,21,1.5,0,0),
        new Scene("level0_pan",1.5,21,1.5,0,0),
        new Scene("level1",6.5,21,3.5,-12,4),
        new Scene("level2",0.5,20,8,0,0),
        new Scene("poolrooms",16.5,22,10.5,-18,10),
        new Scene("inf_grass",8.5,31,8.5,20,1),
        new Scene("level324",48.5,65,21.5,105,0),
        new Scene("overworld",0.5,-60,0.5,15,6)
    };
    private final File out = new File(System.getProperty("bench.out"));
    private final boolean checks = Boolean.getBoolean("bench.checks");
    private final boolean quick = Boolean.getBoolean("bench.quick") || checks;
    private final int warm = quick ? 95 : 120, period=quick?30:90, rounds=quick?1:3;
    private int index=-1, tick,total,round,count,delay;
    private long last,sum;
    private boolean started, ending;
    private final long[] times=new long[65536];
    private PrintWriter frames, gpu, poses;
    private final int[] queries=new int[32];
    private int pending,head;
    private boolean timing;
    private long gpuSum;
    private int gpuCount;

    public void onInitializeClient() {
        try {
            frames = new PrintWriter(new File(out,"frames.csv"));
            gpu = new PrintWriter(new File(out,"post.csv"));
            poses = new PrintWriter(new File(out,"poses.csv"));
        } catch(IOException e){throw new UncheckedIOException(e);}
        frames.println("scene,round,frame,ms");
        gpu.println("scene,round,samples,mean_ms");
        poses.println("scene,x,y,z,yaw,pitch,width,height");
        ClientTickEvents.END_CLIENT_TICK.register(this::tick);
        WorldRenderEvents.START.register(ctx -> frame());
        // 仅采 1/8 帧。异步取回上一批 GPU 时间，避免在渲染线程阻塞等结果。
        VeilEventPlatform.INSTANCE.preVeilPostProcessing((name,p,c)->{
            if(round==0 || !name.getPath().startsWith("vhs") || queries[0]==0) return;
            while (pending>0 && glGetQueryObjecti(queries[head*2+1],GL_QUERY_RESULT_AVAILABLE)!=0){
                gpuSum+=glGetQueryObjecti64(queries[head*2+1],GL_QUERY_RESULT)-glGetQueryObjecti64(queries[head*2],GL_QUERY_RESULT);
                gpuCount++; pending--; head=(head+1)%16;
            }
            if(count%8==0 && pending<16 && !timing){
                glQueryCounter(queries[((head+pending)%16)*2],GL_TIMESTAMP); timing=true;
            }
        });
        VeilEventPlatform.INSTANCE.postVeilPostProcessing((name,p,c)->{
            if(timing && name.getPath().startsWith("vhs")){
                glQueryCounter(queries[((head+pending)%16)*2+1],GL_TIMESTAMP);
                pending++; timing=false;
            }
        });
    }
    private void frame() {
        if(round==0) return;
        long now=System.nanoTime();
        if(last!=0 && count<times.length) {times[count++]=now-last;sum+=now-last;}
        last=now;
    }
    private void finishRound(Scene s) {
        for(int i=0;i<count;i++) frames.println(s.key+","+round+","+i+","+times[i]/1e6);
        frames.flush();
        gpu.println(s.key+","+round+","+gpuCount+","+(gpuCount>0?gpuSum/1e6/gpuCount:0));gpu.flush();
        System.out.printf(Locale.ROOT,"BENCH %s round=%d frames=%d fps=%.2f post=%.3fms%n",s.key,round,count,count*1e9/sum,gpuSum/1e6/Math.max(1,gpuCount));
        last=sum=gpuSum=0; count=gpuCount=pending=head=round=0;timing=false;
    }
    private void photo(MinecraftClient c, String key) {
        var cam=c.gameRenderer.getCamera();var pos=cam.getPos();
        String pose=key+","+pos.x+","+pos.y+","+pos.z+","+cam.getYaw()+","+cam.getPitch()+","+c.getFramebuffer().textureWidth+","+c.getFramebuffer().textureHeight;
        poses.println(pose);poses.flush();
        System.out.println("BENCH photo "+pose);
        ScreenshotRecorder.saveScreenshot(out,key+".png",c.getFramebuffer(),msg->{});
    }
    private void next(MinecraftClient c) {
        tick=delay=0;
        if(++index==scenes.length){
            ending=true;
            frames.close();gpu.close();poses.close();
            if(queries[0]!=0) glDeleteQueries(queries);
            System.out.println("BENCH finished");
            c.world.disconnect();c.disconnect();c.scheduleStop();return;
        }
        var s=scenes[index];
        if(s.key.endsWith("_pan"))return;
        var server=c.getServer();var uuid=c.player.getUuid();
        server.execute(()->{
            var p=server.getPlayerManager().getPlayer(uuid);
            server.getCommandManager().executeWithPrefix(p.getCommandSource().withLevel(4),"level "+s.key);
            p.networkHandler.requestTeleport(s.x,s.y,s.z,s.yaw,s.pitch);
            System.out.println("BENCH entering "+s.key+" "+p.getWorld().getRegistryKey().getValue());
        });
    }
    private static void setProfile(String name) {
        if (name.isEmpty()) return;
        // 原始版本没有预设字段，基准入口必须能在同一份未修改的旧源码上独立编译。
        try {
            var field = ConfigStuff.class.getField("renderProfile");
            for (Object value : field.getType().getEnumConstants()) {
                if (((Enum<?>) value).name().equals(name)) {
                    field.set(null, value);
                    return;
                }
            }
            throw new IllegalArgumentException(name);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    // 仅独立验收实例触发这些特效，正式计时禁止切换预设或重载。
    private void checkEffects(MinecraftClient c, Scene scene) {
        var state = annina.cca_stuff.InitializeComponents.PLAYER.get(c.player);
        if (tick == 1) setProfile("ORIGINAL");
        if (tick == 35) photo(c, scene.key + "_original");
        if (tick == 40) setProfile("PERFORMANCE");
        if (tick == 65) photo(c, scene.key + "_performance");
        if (tick == 70) setProfile("BALANCED");
        switch (scene.key) {
            case "level0" -> {
                if (tick >= 73 && tick < 87) state.setFlashLightOn(true);
                if (tick == 85) photo(c, "flashlight");
                if (tick == 87) state.setFlashLightOn(false);
            }
            case "level1" -> {
                if (tick >= 72 && tick <= 82) state.glitchTimer = 0.8f;
                if (tick == 80) photo(c, "glitch");
                if (tick == 83) state.glitchTimer = 0;
            }
            case "level2" -> {
                if (tick == 72) c.reloadResources();
                if (tick == 86) photo(c, "reloaded");
            }
            case "inf_grass" -> {
                if (tick == 126) ConfigStuff.enableVhsEffectInTheBackrooms = false;
            }
            case "level324" -> {
                if (tick == 27) photo(c, "station_no_vhs");
                if (tick == 28) ConfigStuff.enableVhsEffectInTheBackrooms = true;
            }
        }
    }

    private void tick(MinecraftClient c){
        if(ending)return;
        if(++total>8500){System.err.println("BENCH timeout "+index+" "+c.currentScreen);c.scheduleStop();return;}
        if(!started && c.currentScreen instanceof TitleScreen && c.getOverlay()==null && ++delay>=15){
            started=true;delay=0;
            c.options.pauseOnLostFocus=false;
            c.options.getViewDistance().setValue(8);c.options.getSimulationDistance().setValue(5);
            c.options.getMaxFps().setValue(260); c.options.getEnableVsync().setValue(false);
            c.getWindow().setVsync(false);
            c.options.hudHidden=true;
            // 单独拍摄时关闭随机手持晃动，计时流程仍保留原有效果。
            if(quick){ConfigStuff.enableRealCamera=false; ConfigStuff.enableSmoothCamera=false;}
            if(GL.getCapabilities().OpenGL33) glGenQueries(queries);
            String profile=System.getProperty("bench.profile","");
            setProfile(profile);
            System.out.println("BENCH GPU "+glGetString(GL_RENDERER)+" "+glGetString(GL_VERSION)+" view="+c.options.getViewDistance().getValue()+" cap="+c.getWindow().getFramerateLimit()+" vsync="+c.options.getEnableVsync().getValue()+" profile="+profile);
            var rules=new GameRules();
            rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false,null);
            rules.get(GameRules.DO_MOB_SPAWNING).set(false,null);
            rules.get(GameRules.DO_WEATHER_CYCLE).set(false,null);
            var info=new LevelInfo("RenderBench",GameMode.CREATIVE,false,Difficulty.NORMAL,true,rules,DataConfiguration.SAFE_MODE);
            c.createIntegratedServerLoader().createAndStart("RenderBench-"+System.currentTimeMillis(),info,new GeneratorOptions(441122L,false,false),
                r->r.get(RegistryKeys.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createDimensionsRegistryHolder(),c.currentScreen);
            return;
        }
        if(!started||c.player==null||c.world==null||c.getServer()==null||c.getOverlay()!=null||c.currentScreen!=null)return;
        c.options.hudHidden=true;
        if(index<0){if(++delay>=55)next(c);return;}
        var s=scenes[index];
        if(!c.world.getRegistryKey().getValue().getPath().equals(s.dim()))return;
        tick++;
        if (checks) checkEffects(c, s);
        c.player.setYaw(s.yaw+(s.key.endsWith("_pan")? (float)(45*Math.sin(2*Math.PI*(tick-warm)/period)):0));
        c.player.setPitch(s.pitch);
        if(tick==warm+period*rounds-8 && !s.key.endsWith("_pan")){
            // 最后一轮计时已结束，冻结视角再截图，下一场恢复相机设置。
            ConfigStuff.enableRealCamera=false; ConfigStuff.enableSmoothCamera=false;
        }
        if(tick<warm)return;
        int elapsed=tick-warm;
        if(elapsed<period*rounds){
            if(elapsed%period==0)round=elapsed/period+1;
            if(elapsed%period==period-11)finishRound(s);
            return;
        }
        int t=elapsed-period*rounds;
        if(t==0 && !s.key.endsWith("_pan"))photo(c,s.key);
        if(s.key.equals("poolrooms")||s.key.equals("level0")){
            if(t==5)ConfigStuff.enableShadows=false;
            if(t==45)photo(c,s.key+"_noshadow");
            if(t==50)ConfigStuff.enableShadows=true;
            if(t<88)return;
        }
        if(t>=8){
            ConfigStuff.enableRealCamera=!quick;
            ConfigStuff.enableSmoothCamera=!quick;
            next(c);
        }
    }
}
