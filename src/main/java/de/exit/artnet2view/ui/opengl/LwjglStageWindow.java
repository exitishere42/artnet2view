package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.artnet.DmxUniverseBuffer;
import de.exit.artnet2view.core.dmx.ChannelMapping;
import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.RigProject;
import de.exit.artnet2view.core.model.TrussElement;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWMouseButtonCallback;
import org.lwjgl.glfw.GLFWScrollCallback;
import org.lwjgl.opengl.GL;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.GL_MULTISAMPLE;
import static org.lwjgl.system.MemoryUtil.NULL;

/**
 * Top-level GLFW OpenGL 3.3 Core Profile 3D window for the stage visualizer.
 * Renders the stage floor with unbounded multi-spotlight Blinn-Phong shading,
 * volumetric additive light cones, trusses, and fixtures.
 */
public class LwjglStageWindow {

    private static final Logger log = LoggerFactory.getLogger(LwjglStageWindow.class);

    private final AtomicReference<RigProject> projectRef;
    private final DmxUniverseBuffer dmxBuffer;
    private final AtomicBoolean runningFlag;

    private long window = NULL;
    private final Camera camera = new Camera();

    private double lastMouseX = 0;
    private double lastMouseY = 0;
    private boolean leftMouseDown = false;
    private boolean rightMouseDown = false;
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
        this.projectRef = projectRef;
        this.dmxBuffer = dmxBuffer;
        this.runningFlag = runningFlag;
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
            glClearColor(0.07f, 0.07f, 0.08f, 1.0f);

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
            } else if (button == GLFW_MOUSE_BUTTON_RIGHT) {
                rightMouseDown = (action == GLFW_PRESS);
            }
        });

        glfwSetCursorPosCallback(window, (win, xpos, ypos) -> {
            float dx = (float) (xpos - lastMouseX);
            float dy = (float) (ypos - lastMouseY);
            lastMouseX = xpos;
            lastMouseY = ypos;

            if (leftMouseDown) {
                camera.onMouseDrag(dx, -dy);
            } else if (rightMouseDown) {
                camera.onPan(dx, dy);
            }
        });

        glfwSetScrollCallback(window, (win, xoffset, yoffset) -> {
            camera.onScroll((float) yoffset);
        });

        glfwSetKeyCallback(window, (win, key, scancode, action, mods) -> {
            if (key == GLFW_KEY_ESCAPE && action == GLFW_PRESS) {
                glfwSetWindowShouldClose(window, true);
            }
        });
    }

    private void renderLoop() {
        Mesh floorMesh = PrimitiveMeshFactory.createStageFloor(28.0f, 18.0f);
        Mesh cubeMesh = PrimitiveMeshFactory.createCube();
        Mesh beamMesh = PrimitiveMeshFactory.createLightCone(36, 1.0f, 1.0f);
        Mesh discMesh = PrimitiveMeshFactory.createCircleDisc(36, 1.0f);

        Shader floorShader = new Shader(StageShaders.FLOOR_VERTEX_SHADER, StageShaders.FLOOR_FRAGMENT_SHADER);
        Shader solidShader = new Shader(StageShaders.SOLID_VERTEX_SHADER, StageShaders.SOLID_FRAGMENT_SHADER);
        Shader beamShader = new Shader(StageShaders.BEAM_VERTEX_SHADER, StageShaders.BEAM_FRAGMENT_SHADER);
        Shader discShader = new Shader(StageShaders.SPOT_DISC_VERTEX_SHADER, StageShaders.SPOT_DISC_FRAGMENT_SHADER);

        camera.updateMatrices((float) windowWidth / windowHeight);

        Matrix4f modelMatrix = new Matrix4f();

        while (!glfwWindowShouldClose(window) && runningFlag.get()) {
            glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);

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
            floorShader.setUniform("uBaseColor", 0.09f, 0.09f, 0.11f);

            modelMatrix.identity();
            floorShader.setUniform("uModel", modelMatrix);

            int spotIndex = 0;
            for (Fixture f : fixtures) {
                if (spotIndex >= 64) break;

                FixtureLightState state = evaluateFixtureState(f);
                if (state.intensity > 0.002f) {
                    String prefix = "uSpotlights[" + spotIndex + "].";
                    floorShader.setUniform(prefix + "position", state.worldPos);
                    floorShader.setUniform(prefix + "direction", state.direction);
                    floorShader.setUniform(prefix + "color", state.color);
                    floorShader.setUniform(prefix + "intensity", state.intensity);
                    floorShader.setUniform(prefix + "innerCutoff", (float) Math.cos(Math.toRadians(state.beamAngle * 0.4)));
                    floorShader.setUniform(prefix + "outerCutoff", (float) Math.cos(Math.toRadians(state.beamAngle * 0.5)));
                    floorShader.setUniform(prefix + "range", 35.0f);
                    spotIndex++;
                }
            }
            floorShader.setUniform("uNumSpotlights", spotIndex);
            floorMesh.render();

            // 2. Render Trusses and Fixture Bodies
            solidShader.use();
            solidShader.setUniform("uView", view);
            solidShader.setUniform("uProjection", proj);

            // Render Trusses
            for (TrussElement t : trusses) {
                solidShader.setUniform("uColor", 0.35f, 0.35f, 0.38f);
                float len = (float) t.type().getLengthMeters();
                modelMatrix.identity()
                        .translate((float) t.transform().x(), (float) t.transform().y(), (float) t.transform().z())
                        .rotateY((float) Math.toRadians(t.transform().yaw()))
                        .scale(len, 0.35f, 0.35f);
                solidShader.setUniform("uModel", modelMatrix);
                cubeMesh.render();
            }

            // Render Fixture Bodies
            for (Fixture f : fixtures) {
                solidShader.setUniform("uColor", 0.15f, 0.15f, 0.16f);
                modelMatrix.identity()
                        .translate((float) f.transform().x(), (float) f.transform().y(), (float) f.transform().z())
                        .rotateY((float) Math.toRadians(f.transform().yaw()))
                        .rotateX((float) Math.toRadians(f.transform().pitch()))
                        .scale(0.35f, 0.35f, 0.35f);
                solidShader.setUniform("uModel", modelMatrix);
                cubeMesh.render();
            }

            // 3. Render Volumetric Beams & Floor Spots (Additive Blending)
            glEnable(GL_BLEND);
            glBlendFunc(GL_SRC_ALPHA, GL_ONE);
            glDepthMask(false); // Disable depth write for transparent volumetric cones

            for (Fixture f : fixtures) {
                FixtureLightState state = evaluateFixtureState(f);
                if (state.intensity <= 0.002f) continue;

                // Render Volumetric Beam Cone
                beamShader.use();
                beamShader.setUniform("uView", view);
                beamShader.setUniform("uProjection", proj);
                beamShader.setUniform("uViewPos", camPos);
                beamShader.setUniform("uColor", state.color);
                beamShader.setUniform("uIntensity", state.intensity);
                beamShader.setUniform("uBeamLength", state.beamLength);

                // Orient cone along beam direction
                modelMatrix.identity()
                        .translate(state.worldPos)
                        .rotateY((float) Math.toRadians(state.yaw))
                        .rotateX((float) Math.toRadians(state.pitch))
                        .scale(state.baseRadius, state.beamLength, state.baseRadius);
                beamShader.setUniform("uModel", modelMatrix);
                beamMesh.render();

                // Render Luminous Floor Spot Disc if beam hits stage floor
                if (state.hitsFloor) {
                    discShader.use();
                    discShader.setUniform("uView", view);
                    discShader.setUniform("uProjection", proj);
                    discShader.setUniform("uColor", state.color);
                    discShader.setUniform("uIntensity", state.intensity * 1.2f);

                    modelMatrix.identity()
                            .translate(state.floorHitPos)
                            .scale(state.baseRadius, 1.0f, state.baseRadius);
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
        cubeMesh.cleanup();
        beamMesh.cleanup();
        discMesh.cleanup();

        floorShader.cleanup();
        solidShader.cleanup();
        beamShader.cleanup();
        discShader.cleanup();
    }

    private FixtureLightState evaluateFixtureState(Fixture f) {
        FixtureLightState state = new FixtureLightState();

        int universe = f.universe();
        int channel = f.startChannel();
        int dimmer = dmxBuffer != null ? dmxBuffer.getChannel(universe, channel) : 0;
        int r = dmxBuffer != null ? dmxBuffer.getChannel(universe, channel + 1) : 255;
        int g = dmxBuffer != null ? dmxBuffer.getChannel(universe, channel + 2) : 255;
        int b = dmxBuffer != null ? dmxBuffer.getChannel(universe, channel + 3) : 255;
        int w = dmxBuffer != null ? dmxBuffer.getChannel(universe, channel + 4) : 0;
        int a = dmxBuffer != null ? dmxBuffer.getChannel(universe, channel + 5) : 0; // Amber

        float normDimmer = dimmer / 255.0f;
        float normR = r / 255.0f;
        float normG = g / 255.0f;
        float normB = b / 255.0f;
        float normW = w / 255.0f;
        float normA = a / 255.0f;

        // Color mixing with White and Amber enhancement
        float finalR = Math.min(1.0f, normR + normW * 0.7f + normA * 1.0f);
        float finalG = Math.min(1.0f, normG + normW * 0.7f + normA * 0.75f);
        float finalB = Math.min(1.0f, normB + normW * 0.7f + normA * 0.05f);

        state.color.set(finalR, finalG, finalB);
        state.intensity = normDimmer;
        state.beamAngle = (float) (f.beamAngle() > 0 ? f.beamAngle() : 25.0);

        float fx = (float) f.transform().x();
        float fy = (float) f.transform().y();
        float fz = (float) f.transform().z();
        state.worldPos.set(fx, fy, fz);

        // Rotation angles
        float rotX = (float) f.transform().pitch();
        float rotY = (float) f.transform().yaw();
        state.pitch = rotX;
        state.yaw = rotY;

        // Direction vector (default pointing down -Y)
        Vector3f dir = new Vector3f(0.0f, -1.0f, 0.0f);
        dir.rotateX((float) Math.toRadians(rotX));
        dir.rotateY((float) Math.toRadians(rotY));
        state.direction.set(dir.normalize());

        // Floor collision calculation
        if (state.direction.y < -0.01f) {
            float t = -fy / state.direction.y;
            state.beamLength = Math.max(0.1f, t);
            state.floorHitPos.set(fx + t * state.direction.x, 0.005f, fz + t * state.direction.z);
            state.baseRadius = (float) Math.tan(Math.toRadians(state.beamAngle * 0.5)) * state.beamLength;
            state.hitsFloor = true;
        } else {
            state.beamLength = 22.0f;
            state.baseRadius = (float) Math.tan(Math.toRadians(state.beamAngle * 0.5)) * state.beamLength;
            state.hitsFloor = false;
        }

        return state;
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

    private static class FixtureLightState {
        final Vector3f worldPos = new Vector3f();
        final Vector3f direction = new Vector3f();
        final Vector3f color = new Vector3f(1.0f);
        final Vector3f floorHitPos = new Vector3f();
        float intensity = 0.0f;
        float beamAngle = 25.0f;
        float beamLength = 10.0f;
        float baseRadius = 1.0f;
        float yaw = 0.0f;
        float pitch = 0.0f;
        boolean hitsFloor = false;
    }
}
