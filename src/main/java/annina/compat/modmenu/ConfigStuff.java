package annina.compat.modmenu;

import annina.render.bird.BirdQuality;
import annina.render.grass.GrassQuality;
import eu.midnightdust.lib.config.MidnightConfig;


public class ConfigStuff extends MidnightConfig {
    public static final String VIDEO = "video";
    public static final String SHADERS = "shaders";
    public static final String SERVER = "server";

    @Entry(category = VIDEO)
    public static boolean enableRealCamera = true;

    @Entry(category = VIDEO, isSlider = true, min = 0, max = 10)
    public static float lookRollMultiplier = 7.0f;

    @Entry(category = VIDEO, isSlider = true, min = 0, max = 10)
    public static float strafeRollMultiplier = 7.0f;

    @Entry(category = VIDEO)
    public static boolean enableSmoothCamera = true;

    @Entry(category = VIDEO, isSlider = true, min = 0, max = 1)
    public static float cameraSmoothing = 0.7f;


    @Comment(category = VIDEO)
    public static Comment spacer1;


    @Entry(category = VIDEO)
    public static boolean showHands = false;

    @Entry(category = VIDEO)
    public static boolean useDefaultGUI = false;

    @Entry(category = VIDEO)
    public static boolean enableHint = true;

    // 触边线只提示紧邻的墙。亮场检修需要本地配置和创造/旁观身份同时成立。
    @Entry(category = VIDEO)
    public static boolean tactileOutline = false;
    @Entry(category = VIDEO)
    public static boolean inspectDarkMaze = false;
    @Entry(category = VIDEO)
    public static boolean oceanRoll = true;


    @Comment(category = VIDEO)
    public static Comment spacer2;


    @Comment(category = VIDEO)
    public static Comment VhsAspectRatioComment;

    @Entry(category = VIDEO)
    public static boolean enableVHSAspectRatio = false;



    public enum RenderProfile { ORIGINAL, BALANCED, PERFORMANCE }

    // 仅调整客户端着色器采样预算，不覆盖玩家单独设置的特效开关。
    @Entry(category = SHADERS)
    public static RenderProfile renderProfile = RenderProfile.BALANCED;

    @Entry(category = SHADERS)
    public static boolean enableVhsEffect = true;

    @Entry(category = SHADERS)
    public static boolean enableVhsEffectInTheBackrooms = true;

    @Entry(category = SHADERS, isSlider = true, min = 0, max = 1)
    public static float VHSDistortionMultiplier = 1.0f;

    @Entry(category = SHADERS, min = 10)
    public static int lightRenderDistance = 100;

    public static int getLightRenderDistance() {
        return lightRenderDistance;
    }


    @Comment(category = SHADERS)
    public static Comment spacer3;


    @Entry(category = SHADERS)
    public static boolean enableShadows = true;

    @Entry(category = SHADERS)
    public static boolean enableVolumetricLight = true;

    @Entry(category = SHADERS)
    public static boolean enablePuddles = true;

    @Entry(category = SHADERS)
    public static boolean enableLevel1Fog = true;

    @Entry(category = SHADERS)
    public static boolean renderWaterReflections = true;

    @Entry(category = SHADERS)
    public static boolean renderBlockReflections = true;


    @Comment(category = SHADERS)
    public static Comment spacer4;


    @Entry(category = SHADERS)
    public static boolean motionBlur = true;

    @Entry(category = SHADERS, isSlider = true, min = 0.1, max = 1, precision = 10)
    public static float motionBlurStrength = 0.5f;


    @Comment(category = SHADERS)
    public static Comment spacer5;

    @Entry(category = SHADERS)
    public static GrassQuality grassQuality = GrassQuality.MEDIUM;

    @Entry(category = SHADERS)
    public static BirdQuality birdQuality = BirdQuality.MEDIUM;



    // 服务端控制公开语音片段缓存，关闭后仍可使用语音及音量判定。
    @Entry(category = SERVER)
    public static boolean enableVoiceMimic = true;

    @Entry(category = SERVER, min = 200, max = 1000)
    public static int exitSpawnRadius = 300;

}
