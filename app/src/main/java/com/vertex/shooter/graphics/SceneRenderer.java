package com.vertex.shooter.graphics;

import android.opengl.GLES30;
import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.systems.Game;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** Sube mallas y texturas a la GPU y dibuja lo que describe {@link Scene}. */
public final class SceneRenderer {
    private static final int SHADOW_SIZE = 2048;

    private final Mesh wings;
    private final Scene scene = new Scene();
    private Mesh[] meshes;
    private byte[][] texturePixels;
    private final int[] vao = new int[Scene.MESHES], instanceVbo = new int[Scene.MESHES],
            vertexCount = new int[Scene.MESHES];
    private int program, skyProgram, depthProgram, textures, shadowMap, skyVao;
    private FloatBuffer scratch = direct(Scene.INSTANCE * 64);
    private int width = 1, height = 1;
    private boolean shadows;
    private final Mat4 light = Shaders.lightMatrix();

    private int uViewProj, uLight, uMode, uUseShadow, uFog, uSpecular, uOcclusion, uSun, uEye,
            uFlashPos, uFlashColor, uSkyRight, uSkyUp, uSkyForward, uSkySun, uSkyTime;

    public int visibleObjects, drawCalls;

    public SceneRenderer(Mesh wings) { this.wings = wings; }

    /** Se llama cada vez que Android crea un contexto OpenGL nuevo. */
    public void create(Game game) {
        if (meshes == null) {
            meshes = Scene.buildMeshes(game.arena, wings);
            texturePixels = new byte[Textures.COUNT][];
            for (int i = 0; i < Textures.COUNT; i++) texturePixels[i] = Textures.make(i);
        }
        program = link(Shaders.VERTEX, Shaders.FRAGMENT);
        skyProgram = link(Shaders.SKY_VERTEX, Shaders.SKY_FRAGMENT);
        depthProgram = link(Shaders.DEPTH_VERTEX, Shaders.DEPTH_FRAGMENT);
        uViewProj = location(program, "uViewProj");
        uLight = location(program, "uLightViewProj");
        uMode = location(program, "uMode");
        uUseShadow = location(program, "uUseShadow");
        uFog = location(program, "uFog");
        uSpecular = location(program, "uSpecular");
        uOcclusion = location(program, "uOcclusion");
        uSun = location(program, "uSun");
        uEye = location(program, "uEye");
        uFlashPos = location(program, "uFlashPos");
        uFlashColor = location(program, "uFlashColor");
        uSkyRight = location(skyProgram, "uRight");
        uSkyUp = location(skyProgram, "uUp");
        uSkyForward = location(skyProgram, "uForward");
        uSkySun = location(skyProgram, "uSun");
        uSkyTime = location(skyProgram, "uTime");
        GLES30.glUseProgram(program);
        GLES30.glUniform1i(location(program, "uTextures"), 0);
        GLES30.glUniform1i(location(program, "uShadowMap"), 1);

        uploadMeshes();
        uploadTextures();
        int[] id = new int[1];
        GLES30.glGenVertexArrays(1, id, 0);
        skyVao = id[0];
        shadows = createShadowMap();
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glDepthFunc(GLES30.GL_LEQUAL);
    }

    public void resize(int w, int h) {
        width = w;
        height = h;
    }

    private void uploadMeshes() {
        int[] ids = new int[2];
        for (int i = 0; i < Scene.MESHES; i++) {
            Mesh mesh = meshes[i];
            vertexCount[i] = mesh.vertices;
            GLES30.glGenVertexArrays(1, ids, 0);
            vao[i] = ids[0];
            GLES30.glBindVertexArray(vao[i]);
            GLES30.glGenBuffers(2, ids, 0);
            int floats = mesh.vertices * Mesh.STRIDE;
            FloatBuffer data = direct(floats);
            data.put(mesh.data, 0, floats).position(0);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0]);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floats * 4, data, GLES30.GL_STATIC_DRAW);
            int stride = Mesh.STRIDE * 4;
            attribute(0, 3, stride, 0, 0);
            attribute(1, 3, stride, 12, 0);
            attribute(2, 2, stride, 24, 0);
            attribute(3, 3, stride, 32, 0);
            attribute(4, 3, stride, 44, 0);
            instanceVbo[i] = ids[1];
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo[i]);
            int instance = Scene.INSTANCE * 4;
            for (int column = 0; column < 4; column++) attribute(5 + column, 4, instance, column * 16, 1);
            attribute(9, 4, instance, 64, 1);
        }
        GLES30.glBindVertexArray(0);
    }

    private static void attribute(int index, int size, int stride, int offset, int divisor) {
        GLES30.glEnableVertexAttribArray(index);
        GLES30.glVertexAttribPointer(index, size, GLES30.GL_FLOAT, false, stride, offset);
        GLES30.glVertexAttribDivisor(index, divisor);
    }

    private void uploadTextures() {
        int[] id = new int[1];
        GLES30.glGenTextures(1, id, 0);
        textures = id[0];
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D_ARRAY, textures);
        int s = Textures.SIZE;
        GLES30.glTexImage3D(GLES30.GL_TEXTURE_2D_ARRAY, 0, GLES30.GL_RGBA8, s, s, Textures.COUNT, 0,
                GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, null);
        ByteBuffer pixels = ByteBuffer.allocateDirect(s * s * 4);
        for (int i = 0; i < Textures.COUNT; i++) {
            pixels.position(0);
            pixels.put(texturePixels[i]).position(0);
            GLES30.glTexSubImage3D(GLES30.GL_TEXTURE_2D_ARRAY, 0, 0, 0, i, s, s, 1,
                    GLES30.GL_RGBA, GLES30.GL_UNSIGNED_BYTE, pixels);
        }
        GLES30.glGenerateMipmap(GLES30.GL_TEXTURE_2D_ARRAY);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR_MIPMAP_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_REPEAT);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D_ARRAY, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_REPEAT);
    }

    /** El escenario no se mueve: sus sombras se calculan una sola vez. */
    private boolean createShadowMap() {
        int[] id = new int[1];
        GLES30.glGenTextures(1, id, 0);
        shadowMap = id[0];
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowMap);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT24, SHADOW_SIZE, SHADOW_SIZE, 0,
                GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_INT, null);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_COMPARE_REF_TO_TEXTURE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_FUNC, GLES30.GL_LEQUAL);

        GLES30.glGenFramebuffers(1, id, 0);
        int fbo = id[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, fbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_TEXTURE_2D, shadowMap, 0);
        GLES30.glDrawBuffers(1, new int[]{GLES30.GL_NONE}, 0);
        GLES30.glReadBuffer(GLES30.GL_NONE);
        boolean ok = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE;
        if (ok) {
            GLES30.glViewport(0, 0, SHADOW_SIZE, SHADOW_SIZE);
            GLES30.glEnable(GLES30.GL_DEPTH_TEST);
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
            GLES30.glUseProgram(depthProgram);
            GLES30.glUniformMatrix4fv(location(depthProgram, "uViewProj"), 1, false, light.m, 0);
            Scene.Batch world = new Scene.Batch();
            world.count = 1;
            System.arraycopy(new Mat4().m, 0, world.data, 0, 16);
            draw(Scene.WORLD, world);
        }
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        GLES30.glDeleteFramebuffers(1, id, 0);
        return ok;
    }

    public void draw(Game game) {
        QualityProfile q = game.config.quality;
        scene.compose(game, width / (float) height);
        drawCalls = 0;
        visibleObjects = 0;

        GLES30.glViewport(0, 0, width, height);
        GLES30.glDepthMask(true);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        GLES30.glDisable(GLES30.GL_DEPTH_TEST);
        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(skyProgram);
        GLES30.glUniform3fv(uSkyRight, 1, scene.right, 0);
        GLES30.glUniform3fv(uSkyUp, 1, scene.up, 0);
        GLES30.glUniform3fv(uSkyForward, 1, scene.forward, 0);
        GLES30.glUniform3fv(uSkySun, 1, Shaders.SUN, 0);
        GLES30.glUniform1f(uSkyTime, game.clock);
        GLES30.glBindVertexArray(skyVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);

        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(program);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D_ARRAY, textures);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowMap);
        GLES30.glUniformMatrix4fv(uViewProj, 1, false, scene.viewProj.m, 0);
        GLES30.glUniformMatrix4fv(uLight, 1, false, light.m, 0);
        GLES30.glUniform1f(uUseShadow, shadows && q.shadows ? 1 : 0);
        GLES30.glUniform1f(uFog, q.fog ? 1 : 0);
        GLES30.glUniform1f(uSpecular, q.specular ? 1 : 0);
        GLES30.glUniform1f(uOcclusion, 1);
        GLES30.glUniform3fv(uSun, 1, Shaders.SUN, 0);
        GLES30.glUniform3fv(uEye, 1, scene.eye, 0);
        GLES30.glUniform3fv(uFlashPos, 1, scene.flashPos, 0);
        GLES30.glUniform3fv(uFlashColor, 1, scene.flashColor, 0);

        pass(Scene.SOLID, 0);
        transparent(Scene.ALPHA, Scene.GLOW);

        // Arma: espacio de cámara, con la profundidad limpia para que no atraviese muros.
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glUniformMatrix4fv(uViewProj, 1, false, scene.viewModelProj.m, 0);
        GLES30.glUniform1f(uUseShadow, 0);
        GLES30.glUniform1f(uFog, 0);
        GLES30.glUniform1f(uOcclusion, 0);
        GLES30.glUniform3fv(uSun, 1, Shaders.VIEW_SUN, 0);
        GLES30.glUniform3f(uEye, 0, 0, 0);
        boolean flash = game.muzzleFlash > 0;
        GLES30.glUniform3f(uFlashPos, 0.1f, -0.05f, -0.9f);
        if (!flash) GLES30.glUniform3f(uFlashColor, 0, 0, 0);
        pass(Scene.VIEW, 0);
        transparent(-1, Scene.VIEW_GLOW);
        GLES30.glBindVertexArray(0);
    }

    private void transparent(int alpha, int glow) {
        GLES30.glEnable(GLES30.GL_BLEND);
        GLES30.glDepthMask(false);
        if (alpha >= 0) {
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA);
            pass(alpha, 1);
        }
        GLES30.glBlendFunc(GLES30.GL_ONE, GLES30.GL_ONE);
        pass(glow, 2);
        GLES30.glDepthMask(true);
        GLES30.glDisable(GLES30.GL_BLEND);
    }

    private void pass(int pass, int mode) {
        GLES30.glUniform1i(uMode, mode);
        for (int i = 0; i < Scene.MESHES; i++) draw(i, scene.batches[pass][i]);
    }

    private void draw(int mesh, Scene.Batch batch) {
        if (batch.count == 0) return;
        int floats = batch.count * Scene.INSTANCE;
        if (scratch.capacity() < floats) scratch = direct(floats * 2);
        scratch.position(0);
        scratch.put(batch.data, 0, floats).position(0);
        GLES30.glBindVertexArray(vao[mesh]);
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo[mesh]);
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floats * 4, scratch, GLES30.GL_STREAM_DRAW);
        GLES30.glDrawArraysInstanced(GLES30.GL_TRIANGLES, 0, vertexCount[mesh], batch.count);
        drawCalls++;
        visibleObjects += batch.count;
    }

    private static FloatBuffer direct(int floats) {
        return ByteBuffer.allocateDirect(floats * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
    }

    private static int location(int program, String name) { return GLES30.glGetUniformLocation(program, name); }

    private static int link(String vs, String fs) {
        int program = GLES30.glCreateProgram();
        GLES30.glAttachShader(program, compile(GLES30.GL_VERTEX_SHADER, vs));
        GLES30.glAttachShader(program, compile(GLES30.GL_FRAGMENT_SHADER, fs));
        GLES30.glLinkProgram(program);
        int[] ok = new int[1];
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException("Enlace: " + GLES30.glGetProgramInfoLog(program));
        return program;
    }

    private static int compile(int type, String source) {
        int shader = GLES30.glCreateShader(type);
        GLES30.glShaderSource(shader, source);
        GLES30.glCompileShader(shader);
        int[] ok = new int[1];
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, ok, 0);
        if (ok[0] == 0) throw new IllegalStateException("Shader: " + GLES30.glGetShaderInfoLog(shader));
        return shader;
    }
}
