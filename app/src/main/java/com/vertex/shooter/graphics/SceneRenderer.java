package com.vertex.shooter.graphics;

import android.opengl.GLES30;
import com.vertex.shooter.optimization.QualityProfile;
import com.vertex.shooter.systems.Game;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.nio.ShortBuffer;

/** Sube mallas y texturas a la GPU y dibuja lo que describe {@link Scene}. */
public final class SceneRenderer {
    private static final int SHADOW_SIZE = 2048;
    /** Lado de los trozos del escenario, en metros. */
    private static final float WORLD_CELL = 14f;

    private final Mesh wings;
    private final Scene scene = new Scene();
    private Mesh[] meshes;
    private byte[][] texturePixels;
    private IndexedMesh[] indexed;
    private final int[] vao = new int[Scene.MESHES], instanceVbo = new int[Scene.MESHES],
            indexType = new int[Scene.MESHES];
    /** La primera pasada de sombras dibuja el escenario entero. */
    private boolean culling;
    private int program, skyProgram, depthProgram, textures, shadowMap, skyVao;
    private int groundMap, dynamicMap, dynamicFbo, dynamicSize, uDynamicViewProj, uDynamic, uRim, uInvSize, uFx,
            uDepthViewProj;
    private byte[] groundPixels;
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
            // Las texturas se generan en paralelo para que el juego arranque antes.
            byte[][] pixels = new byte[Textures.COUNT][];
            Thread[] workers = new Thread[Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 1))];
            for (int w = 0; w < workers.length; w++) {
                int first = w, step = workers.length;
                workers[w] = new Thread(() -> {
                    for (int i = first; i < Textures.COUNT; i += step) pixels[i] = Textures.make(i);
                });
                workers[w].start();
            }
            meshes = Scene.buildMeshes(game.arena, wings);
            indexed = new IndexedMesh[Scene.MESHES];
            for (int i = 0; i < Scene.MESHES; i++) {
                indexed[i] = IndexedMesh.of(meshes[i], i == Scene.WORLD ? WORLD_CELL : 0);
            }
            for (Thread worker : workers) {
                try {
                    worker.join();
                } catch (InterruptedException e) {
                    throw new IllegalStateException(e);
                }
            }
            texturePixels = pixels;
            groundPixels = GroundShade.make(game.arena);
        }
        culling = false;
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
        GLES30.glUniform1i(location(program, "uGround"), 2);
        GLES30.glUniform1i(location(program, "uDynamicMap"), 3);
        uDynamicViewProj = location(program, "uDynamicViewProj");
        uDynamic = location(program, "uDynamic");
        uRim = location(program, "uRim");
        uInvSize = location(program, "uInvSize");
        uFx = location(program, "uFx");
        uDepthViewProj = location(depthProgram, "uViewProj");

        uploadMeshes();
        uploadTextures();
        int[] id = new int[1];
        GLES30.glGenVertexArrays(1, id, 0);
        skyVao = id[0];
        shadows = createShadowMap();
        uploadGround();
        dynamicSize = 0; // contexto nuevo: se vuelve a crear cuando haga falta
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glDepthFunc(GLES30.GL_LEQUAL);
    }

    public void resize(int w, int h) {
        width = w;
        height = h;
    }

    private void uploadMeshes() {
        int[] ids = new int[3];
        for (int i = 0; i < Scene.MESHES; i++) {
            IndexedMesh mesh = indexed[i];
            GLES30.glGenVertexArrays(1, ids, 0);
            vao[i] = ids[0];
            GLES30.glBindVertexArray(vao[i]);
            GLES30.glGenBuffers(3, ids, 0);
            int floats = mesh.vertexCount * Mesh.STRIDE;
            FloatBuffer data = direct(floats);
            data.put(mesh.vertices, 0, floats).position(0);
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, ids[0]);
            GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, floats * 4, data, GLES30.GL_STATIC_DRAW);
            int stride = Mesh.STRIDE * 4;
            attribute(0, 3, stride, 0, 0);
            attribute(1, 3, stride, 12, 0);
            attribute(2, 2, stride, 24, 0);
            attribute(3, 3, stride, 32, 0);
            attribute(4, 3, stride, 44, 0);
            uploadIndices(i, mesh, ids[2]);
            instanceVbo[i] = ids[1];
            GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, instanceVbo[i]);
            int instance = Scene.INSTANCE * 4;
            for (int column = 0; column < 4; column++) attribute(5 + column, 4, instance, column * 16, 1);
            attribute(9, 4, instance, 64, 1);
        }
        GLES30.glBindVertexArray(0);
    }

    /** Índices de 16 bits cuando caben, que ocupan la mitad. */
    private void uploadIndices(int i, IndexedMesh mesh, int buffer) {
        int count = mesh.indices.length;
        boolean small = mesh.vertexCount <= 0xFFFF;
        indexType[i] = small ? GLES30.GL_UNSIGNED_SHORT : GLES30.GL_UNSIGNED_INT;
        ByteBuffer bytes = ByteBuffer.allocateDirect(count * (small ? 2 : 4)).order(ByteOrder.nativeOrder());
        if (small) {
            ShortBuffer view = bytes.asShortBuffer();
            for (int index : mesh.indices) view.put((short) index);
        } else {
            IntBuffer view = bytes.asIntBuffer();
            view.put(mesh.indices);
        }
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, buffer);
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, bytes.capacity(), bytes, GLES30.GL_STATIC_DRAW);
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

    private void uploadGround() {
        int[] id = new int[1];
        GLES30.glGenTextures(1, id, 0);
        groundMap = id[0];
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, groundMap);
        int s = GroundShade.SIZE;
        ByteBuffer pixels = ByteBuffer.allocateDirect(s * s);
        pixels.put(groundPixels).position(0);
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 1);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_R8, s, s, 0, GLES30.GL_RED,
                GLES30.GL_UNSIGNED_BYTE, pixels);
        GLES30.glPixelStorei(GLES30.GL_UNPACK_ALIGNMENT, 4);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
    }

    /** Textura de profundidad con comparación por hardware, más su framebuffer. */
    private boolean createDynamicMap(int size) {
        int[] id = new int[1];
        if (dynamicSize != 0) {
            id[0] = dynamicMap;
            GLES30.glDeleteTextures(1, id, 0);
            id[0] = dynamicFbo;
            GLES30.glDeleteFramebuffers(1, id, 0);
        }
        GLES30.glGenTextures(1, id, 0);
        dynamicMap = id[0];
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dynamicMap);
        GLES30.glTexImage2D(GLES30.GL_TEXTURE_2D, 0, GLES30.GL_DEPTH_COMPONENT16, size, size, 0,
                GLES30.GL_DEPTH_COMPONENT, GLES30.GL_UNSIGNED_SHORT, null);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MIN_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_MAG_FILTER, GLES30.GL_LINEAR);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_S, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_WRAP_T, GLES30.GL_CLAMP_TO_EDGE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_MODE, GLES30.GL_COMPARE_REF_TO_TEXTURE);
        GLES30.glTexParameteri(GLES30.GL_TEXTURE_2D, GLES30.GL_TEXTURE_COMPARE_FUNC, GLES30.GL_LEQUAL);
        GLES30.glGenFramebuffers(1, id, 0);
        dynamicFbo = id[0];
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dynamicFbo);
        GLES30.glFramebufferTexture2D(GLES30.GL_FRAMEBUFFER, GLES30.GL_DEPTH_ATTACHMENT,
                GLES30.GL_TEXTURE_2D, dynamicMap, 0);
        GLES30.glDrawBuffers(1, new int[]{GLES30.GL_NONE}, 0);
        GLES30.glReadBuffer(GLES30.GL_NONE);
        boolean ok = GLES30.glCheckFramebufferStatus(GLES30.GL_FRAMEBUFFER) == GLES30.GL_FRAMEBUFFER_COMPLETE;
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        dynamicSize = size;
        return ok;
    }

    private boolean dynamicOk;
    private float rim;

    /** Sombras de los combatientes y de lo que cae: se recalculan en cada fotograma. */
    private boolean dynamicShadows(QualityProfile q) {
        if (!shadows || q.dynamicShadow == 0) return false;
        if (dynamicSize != q.dynamicShadow) dynamicOk = createDynamicMap(q.dynamicShadow);
        if (!dynamicOk) return false;
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, dynamicFbo);
        GLES30.glViewport(0, 0, dynamicSize, dynamicSize);
        GLES30.glDepthMask(true);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glUseProgram(depthProgram);
        GLES30.glUniformMatrix4fv(uDepthViewProj, 1, false, scene.dynamicLight.m, 0);
        GLES30.glEnable(GLES30.GL_POLYGON_OFFSET_FILL);
        GLES30.glPolygonOffset(2f, 4f);
        for (int i = 0; i < Scene.MESHES; i++) {
            if (Scene.castsShadow(i)) draw(i, scene.batches[Scene.SOLID][i]);
        }
        GLES30.glDisable(GLES30.GL_POLYGON_OFFSET_FILL);
        GLES30.glBindFramebuffer(GLES30.GL_FRAMEBUFFER, 0);
        return true;
    }

    public void draw(Game game) {
        QualityProfile q = game.config.quality;
        scene.compose(game, width / (float) height);
        drawCalls = 0;
        visibleObjects = 0;
        boolean dynamic = dynamicShadows(q);
        visibleObjects = 0;

        GLES30.glViewport(0, 0, width, height);
        GLES30.glDepthMask(true);
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT | GLES30.GL_DEPTH_BUFFER_BIT);

        GLES30.glDisable(GLES30.GL_BLEND);
        GLES30.glEnable(GLES30.GL_DEPTH_TEST);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
        GLES30.glUseProgram(program);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE0);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D_ARRAY, textures);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE1);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, shadowMap);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE2);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, groundMap);
        GLES30.glActiveTexture(GLES30.GL_TEXTURE3);
        GLES30.glBindTexture(GLES30.GL_TEXTURE_2D, dynamic ? dynamicMap : shadowMap);
        GLES30.glUniformMatrix4fv(uDynamicViewProj, 1, false, scene.dynamicLight.m, 0);
        GLES30.glUniform1f(uDynamic, dynamic ? 1 : 0);
        GLES30.glUniform2f(uInvSize, 1f / width, 1f / height);
        GLES30.glUniform1f(uFx, q.ordinal()); // los efectos por píxel más caros, solo si el ajuste lo permite
        rim = q == QualityProfile.LOW ? 0f : 0.34f;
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

        culling = true;
        pass(Scene.SOLID, 0);
        sky(game);
        GLES30.glUseProgram(program);
        transparent(Scene.ALPHA, Scene.GLOW);

        // Arma: espacio de cámara, con la profundidad limpia para que no atraviese muros.
        GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT);
        GLES30.glUniformMatrix4fv(uViewProj, 1, false, scene.viewModelProj.m, 0);
        GLES30.glUniform1f(uUseShadow, 0);
        GLES30.glUniform1f(uFog, 0);
        GLES30.glUniform1f(uOcclusion, 0);
        GLES30.glUniform1f(uDynamic, 0);
        GLES30.glUniform3fv(uSun, 1, Shaders.VIEW_SUN, 0);
        GLES30.glUniform3f(uEye, 0, 0, 0);
        boolean flash = game.muzzleFlash > 0;
        GLES30.glUniform3f(uFlashPos, 0.1f, -0.05f, -0.9f);
        if (!flash) GLES30.glUniform3f(uFlashColor, 0, 0, 0);
        pass(Scene.VIEW, 0);
        transparent(-1, Scene.VIEW_GLOW);
        GLES30.glBindVertexArray(0);
    }

    /** Se pinta después de lo sólido: así solo se calcula en los píxeles donde de verdad se ve. */
    private void sky(Game game) {
        GLES30.glDisable(GLES30.GL_CULL_FACE);
        GLES30.glDepthMask(false);
        GLES30.glUseProgram(skyProgram);
        GLES30.glUniform3fv(uSkyRight, 1, scene.right, 0);
        GLES30.glUniform3fv(uSkyUp, 1, scene.up, 0);
        GLES30.glUniform3fv(uSkyForward, 1, scene.forward, 0);
        GLES30.glUniform3fv(uSkySun, 1, Shaders.SUN, 0);
        GLES30.glUniform1f(uSkyTime, game.clock);
        GLES30.glBindVertexArray(skyVao);
        GLES30.glDrawArrays(GLES30.GL_TRIANGLES, 0, 3);
        drawCalls++;
        GLES30.glDepthMask(true);
        GLES30.glEnable(GLES30.GL_CULL_FACE);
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
        for (int i = 0; i < Scene.MESHES; i++) {
            // Contraluz suave en los combatientes para que destaquen del fondo.
            GLES30.glUniform1f(uRim, pass == Scene.SOLID && i >= Scene.HEAD && i <= Scene.FOREARM ? rim : 0f);
            draw(i, scene.batches[pass][i]);
        }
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
        IndexedMesh m = indexed[mesh];
        if (mesh != Scene.WORLD || !culling) {
            elements(mesh, 0, m.indices.length, batch.count);
        } else {
            // Solo los trozos del escenario que ve la cámara; los seguidos se dibujan de una vez.
            int from = 0, length = 0;
            for (int c = 0; c < m.chunkStart.length; c++) {
                float[] b = m.bounds;
                if (scene.frustum.sphereVisible(b[c * 4], b[c * 4 + 1], b[c * 4 + 2], b[c * 4 + 3])) {
                    if (length == 0) from = m.chunkStart[c];
                    length += m.chunkCount[c];
                } else if (length > 0) {
                    elements(mesh, from, length, batch.count);
                    length = 0;
                }
            }
            if (length > 0) elements(mesh, from, length, batch.count);
        }
        visibleObjects += batch.count;
    }

    private void elements(int mesh, int first, int count, int instances) {
        int size = indexType[mesh] == GLES30.GL_UNSIGNED_SHORT ? 2 : 4;
        GLES30.glDrawElementsInstanced(GLES30.GL_TRIANGLES, count, indexType[mesh], first * size, instances);
        drawCalls++;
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
