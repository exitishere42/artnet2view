package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.artnet.DmxUniverseBuffer;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.core.model.TrussElement;
import de.exit.artnet2view.core.model.TrussType;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.opengl.GL;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.GL_MULTISAMPLE;
import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * Top-level GLFW OpenGL 3.3 Core Profile 3D window for the stage visualizer.
 * Renders the stage floor with unbounded multi-spotlight Blinn-Phong shading,
 * realistic F34 aluminum 4-point truss models, volumetric light beams, and floor projection spots.
 */
public class LwjglStageWindow {

    private static final Logger log = LoggerFactory.getLogger(LwjglStageWindow.class);

    private final AtomicReference<RigProject> projectRef;
    private final DmxUniverseBuffer dmxBuffer;
    private final AtomicBoolean runningFlag;
    private final Supplier<Float> hazeDensitySupplier;

    private long window = NULL;
    private final Camera camera = new Camera();

    private double lastMouseX = 0;
    private double lastMouseY = 0;
    private boolean leftMouseDown = false;
    private boolean middleMouseDown = false;
    private int windowWidth = 1280;
    private int windowHeight = 720;

    /**
     * Constructs the GLFW OpenGL stage visualizer window.
     *
     * @param projectRef reference to active rig project
     * @param dmxBuffer DMX universe buffer
     * @param runningFlag atomic flag controlling loop execution
     */
    public LwjglStageWindow(AtomicReference<RigProject> projectRef, DmxUniverseBuffer dmxBuffer, AtomicBoolean runningFlag) {
        this(projectRef, dmxBuffer, runningFlag, () -> 0.35f);
    }

    /**
     * Constructs the GLFW OpenGL stage visualizer window with live haze density supplier.
     *
     * @param projectRef          reference to active rig project
     * @param dmxBuffer           DMX universe buffer
     * @param runningFlag         atomic flag controlling loop execution
     * @param hazeDensitySupplier supplier returning current haze density (0.0 - 1.0)
     */
    public LwjglStageWindow(
            AtomicReference<RigProject> projectRef,
            DmxUniverseBuffer dmxBuffer,
            AtomicBoolean runningFlag,
            Supplier<Float> hazeDensitySupplier
    ) {
        this.projectRef = projectRef;
        this.dmxBuffer = dmxBuffer;
        this.runningFlag = runningFlag;
        this.hazeDensitySupplier = hazeDensitySupplier != null ? hazeDensitySupplier : () -> 0.35f;
    }

    /**
     * Initializes GLFW, creates OpenGL context, and executes the render loop.
     */
    public void run() {
        GLFWErrorCallback.createPrint(System.err).set();

        if (!glfwInit()) {
            throw new IllegalStateException("Unable to initialize GLFW");
        }

        try {
            glfwDefaultWindowHints();
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            glfwWindowHint(GLFW_RESIZABLE, GLFW_TRUE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 3);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 3);
            glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
            glfwWindowHint(GLFW_SAMPLES, 4);

            this.window = glfwCreateWindow(windowWidth, windowHeight, "artnet2view - 3D Stage (OpenGL 3.3 Core)", NULL, NULL);
            if (window == NULL) {
                throw new RuntimeException("Failed to create GLFW window");
            }

            setupCallbacks();

            glfwMakeContextCurrent(window);
            glfwSwapInterval(1); // Enable V-Sync (60 FPS)
            glfwShowWindow(window);

            GL.createCapabilities();

            glEnable(GL_DEPTH_TEST);
            glDepthFunc(GL_LEQUAL);
            glEnable(GL_MULTISAMPLE);
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);
            glClearColor(0.06f, 0.06f, 0.07f, 1.0f);

            renderLoop();
        } finally {
            cleanup();
        }
    }

    private void setupCallbacks() {
        glfwSetFramebufferSizeCallback(window, (win, w, h) -> {
            this.windowWidth = Math.max(w, 1);
            this.windowHeight = Math.max(h, 1);
            glViewport(0, 0, windowWidth, windowHeight);
            camera.updateMatrices((float) windowWidth / windowHeight);
        });

        glfwSetMouseButtonCallback(window, (win, button, action, mods) -> {
            if (button == GLFW_MOUSE_BUTTON_LEFT) {
                leftMouseDown = (action == GLFW_PRESS);
            } else if (button == GLFW_MOUSE_BUTTON_MIDDLE) {
                middleMouseDown = (action == GLFW_PRESS);
            }
        });

        glfwSetCursorPosCallback(window, (win, xpos, ypos) -> {
            float dx = (float) (xpos - lastMouseX);
            float dy = (float) (ypos - lastMouseY);
            lastMouseX = xpos;
            lastMouseY = ypos;

            if (leftMouseDown) {
                camera.onMouseDrag(dx, dy);
            } else if (middleMouseDown) {
                camera.onPan(dx, dy);
            }
        });

        glfwSetScrollCallback(window, (win, xoffset, yoffset) -> {
            camera.onScroll((float) yoffset, (float) lastMouseX, (float) lastMouseY, windowWidth, windowHeight);
        });

        glfwSetKeyCallback(window, (win, key, scancode, action, mods) -> {
            if (key == GLFW_KEY_ESCAPE && action == GLFW_PRESS) {
                glfwSetWindowShouldClose(window, true);
            }
        });
    }

    private void renderLoop() {
        Mesh floorMesh = PrimitiveMeshFactory.createStageFloor(
                FixtureDmxEvaluator.STAGE_FLOOR_WIDTH,
                FixtureDmxEvaluator.STAGE_FLOOR_DEPTH
        );
        Mesh beamMesh = PrimitiveMeshFactory.createLightFrustum(36);
        Mesh discMesh = PrimitiveMeshFactory.createCircleDisc(36, 1.0f);

        // Cached Wavefront OBJ and procedural 3D meshes for trusses and fixtures
        ModelLibrary modelLibrary = new ModelLibrary();

        Shader floorShader = new Shader(StageShaders.FLOOR_VERTEX_SHADER, StageShaders.FLOOR_FRAGMENT_SHADER);
        Shader solidShader = new Shader(StageShaders.SOLID_VERTEX_SHADER, StageShaders.SOLID_FRAGMENT_SHADER);
        Shader beamShader = new Shader(StageShaders.BEAM_VERTEX_SHADER, StageShaders.BEAM_FRAGMENT_SHADER);
        Shader discShader = new Shader(StageShaders.SPOT_DISC_VERTEX_SHADER, StageShaders.SPOT_DISC_FRAGMENT_SHADER);

        camera.updateMatrices((float) windowWidth / windowHeight);

        Matrix4f modelMatrix = new Matrix4f();
        double lastFrameTime = glfwGetTime();

        while (!glfwWindowShouldClose(window) && runningFlag.get()) {
            double now = glfwGetTime();
            float dt = (float) Math.min(0.1, Math.max(0.0001, now - lastFrameTime));
            lastFrameTime = now;

            glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

            camera.update(dt);
            camera.updateMatrices((float) windowWidth / windowHeight);
            Matrix4f view = camera.getViewMatrix();
            Matrix4f proj = camera.getProjectionMatrix();
            Vector3f camPos = camera.getPosition();

            RigProject project = projectRef.get();
            List<Fixture> fixtures = (project != null) ? project.getFixtures() : List.of();
            List<TrussElement> trusses = (project != null) ? project.getTrusses() : List.of();

            // 1. Render Stage Floor with Multi-Spotlight Blinn-Phong Shader
            floorShader.use();
            floorShader.setUniform("uView", view);
            floorShader.setUniform("uProjection", proj);
            floorShader.setUniform("uViewPos", camPos);
            floorShader.setUniform("uBaseColor", 0.08f, 0.08f, 0.10f);

            modelMatrix.identity();
            floorShader.setUniform("uModel", modelMatrix);

            int spotIndex = 0;
            for (Fixture f : fixtures) {
                if (spotIndex >= 64) break;

                FixtureDmxEvaluator.LightState state = FixtureDmxEvaluator.evaluate(f, dmxBuffer);
                if (state.intensity() > 0.002f) {
                    String prefix = "uSpotlights[" + spotIndex + "].";
                    floorShader.setUniform(prefix + "position", state.worldPos());
                    floorShader.setUniform(prefix + "direction", state.direction());
                    floorShader.setUniform(prefix + "color", state.color());
                    floorShader.setUniform(prefix + "intensity", state.intensity());
                    floorShader.setUniform(prefix + "innerCutoff", (float) Math.cos(Math.toRadians(state.beamAngle() * 0.4)));
                    floorShader.setUniform(prefix + "outerCutoff", (float) Math.cos(Math.toRadians(state.beamAngle() * 0.5)));
                    floorShader.setUniform(prefix + "range", 35.0f);
                    spotIndex++;
                }
            }
            floorShader.setUniform("uNumSpotlights", spotIndex);
            floorMesh.render();

            // 2. Render Realistic F34 Aluminum Trusses and Fixture Bodies
            solidShader.use();
            solidShader.setUniform("uView", view);
            solidShader.setUniform("uProjection", proj);

            // Render Aluminum Trusses (Silver Metallic)
            solidShader.setUniform("uColor", 0.70f, 0.74f, 0.78f);
            for (TrussElement t : trusses) {
                Mesh tMesh = modelLibrary.getTrussMesh(t.type());
                float tx = (float) t.transform().x();
                float ty = (float) -t.transform().y(); // Invert Y: negative Y in model is positive height in world!
                float tz = (float) t.transform().z();

                modelMatrix.identity()
                        .translate(tx, ty, tz)
                        .rotateY((float) Math.toRadians(t.transform().yaw()))
                        .rotateX((float) Math.toRadians(-t.transform().pitch()));
                solidShader.setUniform("uModel", modelMatrix);
                tMesh.render();
            }

            // Render Fixture Bodies (White for COBPAR70WH, Matte Dark Gray for standard fixtures)
            for (Fixture f : fixtures) {
                FixtureDmxEvaluator.LightState state = FixtureDmxEvaluator.evaluate(f, dmxBuffer);
                solidShader.setUniform("uColor", ModelLibrary.getFixtureBodyColor(f));
                if (f.type().isMovingHead()) {
                    // 1. Static Base
                    modelMatrix.identity()
                            .translate(state.worldPos())
                            .rotateY((float) Math.toRadians(f.transform().yaw()));
                    solidShader.setUniform("uModel", modelMatrix);
                    modelLibrary.getMovingHeadBaseMesh().render();

                    // 2. Yoke (rotates with Pan / Yaw)
                    modelMatrix.identity()
                            .translate(state.worldPos())
                            .rotateY((float) Math.toRadians(state.yaw()));
                    solidShader.setUniform("uModel", modelMatrix);
                    modelLibrary.getMovingHeadYokeMesh().render();

                    // 3. Head (rotates with Pan / Yaw and tilts with Pitch)
                    modelMatrix.identity()
                            .translate(state.worldPos())
                            .rotateY((float) Math.toRadians(state.yaw()))
                            .rotateX((float) Math.toRadians(-state.pitch()));
                    solidShader.setUniform("uModel", modelMatrix);
                    modelLibrary.getMovingHeadHeadMesh().render();
                } else {
                    Mesh fMesh = modelLibrary.getFixtureMesh(f);
                    float modelScale = ModelLibrary.getFixtureModelScale(f);
                    modelMatrix.identity()
                            .translate(state.worldPos())
                            .rotateY((float) Math.toRadians(state.yaw()))
                            .rotateX((float) Math.toRadians(-state.pitch()))
                            .scale(modelScale, modelScale, modelScale);
                    solidShader.setUniform("uModel", modelMatrix);
                    fMesh.render();
                }
            }

            // 3. Render Volumetric Beams & Floor Spots (Additive Blending)
            glDisable(GL_CULL_FACE);
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE);
            glDepthMask(false); // Disable depth write for transparent volumetric cones

            for (Fixture f : fixtures) {
                FixtureDmxEvaluator.LightState state = FixtureDmxEvaluator.evaluate(f, dmxBuffer);
                if (state.intensity() <= 0.002f) continue;

                // Render Volumetric Beam Frustum starting across the full fixture lens
                ModelLibrary.BeamOriginParams beamOrigin = ModelLibrary.getBeamOriginParams(f);
                beamShader.use();
                beamShader.setUniform("uView", view);
                beamShader.setUniform("uProjection", proj);
                beamShader.setUniform("uViewPos", camPos);
                beamShader.setUniform("uColor", state.color());
                beamShader.setUniform("uIntensity", state.intensity());
                // Extend cone past floor center hit so even the shallowest top edge reaches Y=0 (clipped by fragment shader)
                float rawLength = Math.max(0.2f, state.beamLength() + beamOrigin.lensOffsetY());
                float renderLength = state.hitsFloor() ? rawLength * 1.6f : rawLength;
                float renderBottomRadius = state.hitsFloor() ? state.baseRadius() * 1.6f : state.baseRadius();

                beamShader.setUniform("uTopRadius", beamOrigin.topRadius());
                beamShader.setUniform("uBottomRadius", renderBottomRadius);
                beamShader.setUniform("uBeamLength", renderLength);
                beamShader.setUniform("uLensOffsetY", beamOrigin.lensOffsetY());
                beamShader.setUniform("uHazeDensity", hazeDensitySupplier.get());

                // Orient frustum from fixture lens along beam direction
                modelMatrix.identity()
                        .translate(state.worldPos())
                        .rotateY((float) Math.toRadians(state.yaw()))
                        .rotateX((float) Math.toRadians(-state.pitch()));
                beamShader.setUniform("uModel", modelMatrix);
                beamMesh.render();

                // Render Emissive Lens Glow at fixture aperture
                discShader.use();
                discShader.setUniform("uView", view);
                discShader.setUniform("uProjection", proj);
                discShader.setUniform("uColor", state.color());
                discShader.setUniform("uIntensity", Math.min(1.0f, state.intensity() * 1.1f));
                float lensRadius = beamOrigin.topRadius() * 1.15f;
                modelMatrix.identity()
                        .translate(state.worldPos())
                        .rotateY((float) Math.toRadians(state.yaw()))
                        .rotateX((float) Math.toRadians(-state.pitch()))
                        .translate(0.0f, beamOrigin.lensOffsetY() - 0.004f, 0.0f)
                        .scale(lensRadius, 1.0f, lensRadius);
                discShader.setUniform("uModel", modelMatrix);
                discMesh.render();

                // Render Luminous Floor Spot Disc if beam hits stage floor
                if (state.hitsFloor()) {
                    discShader.use();
                    discShader.setUniform("uView", view);
                    discShader.setUniform("uProjection", proj);
                    discShader.setUniform("uColor", state.color());
                    discShader.setUniform("uIntensity", state.intensity() * 1.5f);

                    modelMatrix.identity()
                            .translate(state.floorHitPos())
                            .scale(state.baseRadius(), 1.0f, state.baseRadius());
                    discShader.setUniform("uModel", modelMatrix);
                    discMesh.render();
                }
            }

            glDepthMask(true);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE_MINUS_SRC_ALPHA);

            glfwSwapBuffers(window);
            glfwPollEvents();
        }

        // Cleanup GL Resources
        floorMesh.cleanup();
        beamMesh.cleanup();
        discMesh.cleanup();
        modelLibrary.cleanup();

        floorShader.cleanup();
        solidShader.cleanup();
        beamShader.cleanup();
        discShader.cleanup();
    }

    private void cleanup() {
        if (window != NULL) {
            glfwDestroyWindow(window);
            window = NULL;
        }
        glfwTerminate();
        GLFWErrorCallback callback = glfwSetErrorCallback(null);
        if (callback != null) {
            callback.free();
        }
    }
}
