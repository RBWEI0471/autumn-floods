package com.yhy.autumnfloods.guard;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yhy.autumnfloods.AutumnFloods;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;

@Mod.EventBusSubscriber(modid=AutumnFloods.ID,value=Dist.CLIENT)
public final class GuardRenderer {
    private record Box(String dimension,double x0,double y0,double z0,double x1,double y1,double z1,float r,float g,float b) {}
    private static final List<Box> boxes=new ArrayList<>();
    private GuardRenderer() {}
    public static void accept(CompoundTag tag) {
        if(tag.getBoolean("reset")){boxes.clear();return;}
        boxes.add(new Box(tag.getString("dim"),tag.getDouble("x0"),tag.getDouble("y0"),tag.getDouble("z0"),tag.getDouble("x1"),tag.getDouble("y1"),tag.getDouble("z1"),tag.getFloat("r"),tag.getFloat("g"),tag.getFloat("b")));
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        boxes.clear();
    }
    @SubscribeEvent public static void render(RenderLevelStageEvent event) {
        if(event.getStage()!=RenderLevelStageEvent.Stage.AFTER_PARTICLES||boxes.isEmpty())return;
        var mc=Minecraft.getInstance();if(mc.player==null||mc.level==null)return;
        String dimension=mc.level.dimension().location().toString();var camera=event.getCamera().getPosition();
        var source=mc.renderBuffers().bufferSource();var type=RenderType.debugQuads();VertexConsumer vertices=null;
        var matrix=event.getPoseStack().last().pose();
        for(var box:boxes) {
            if(!box.dimension().equals(dimension))continue;
            if(vertices==null)vertices=source.getBuffer(type);
            float x0=(float)(box.x0()-0.002-camera.x),y0=(float)(box.y0()-0.002-camera.y),z0=(float)(box.z0()-0.002-camera.z);
            float x1=(float)(box.x1()+0.002-camera.x),y1=(float)(box.y1()+0.002-camera.y),z1=(float)(box.z1()+0.002-camera.z);
            face(vertices,matrix,box,new float[][]{{x0,y0,z0},{x0,y0,z1},{x0,y1,z1},{x0,y1,z0}});
            face(vertices,matrix,box,new float[][]{{x1,y0,z1},{x1,y0,z0},{x1,y1,z0},{x1,y1,z1}});
            face(vertices,matrix,box,new float[][]{{x0,y0,z1},{x0,y0,z0},{x1,y0,z0},{x1,y0,z1}});
            face(vertices,matrix,box,new float[][]{{x0,y1,z0},{x0,y1,z1},{x1,y1,z1},{x1,y1,z0}});
            face(vertices,matrix,box,new float[][]{{x1,y0,z0},{x0,y0,z0},{x0,y1,z0},{x1,y1,z0}});
            face(vertices,matrix,box,new float[][]{{x0,y0,z1},{x1,y0,z1},{x1,y1,z1},{x0,y1,z1}});
        }
        if(vertices==null)return;
        RenderSystem.enableDepthTest();RenderSystem.depthMask(false);
        try{source.endBatch(type);}finally{RenderSystem.depthMask(true);RenderSystem.enableDepthTest();}
    }
    private static void face(VertexConsumer vertices,Matrix4f matrix,Box box,float[][] corners) {
        for(var p:corners)vertices.vertex(matrix,p[0],p[1],p[2]).color(box.r(),box.g(),box.b(),0.14f).endVertex();
    }
}
