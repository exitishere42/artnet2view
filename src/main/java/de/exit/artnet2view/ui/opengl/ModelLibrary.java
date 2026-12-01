package de.exit.artnet2view.ui.opengl;

import de.exit.artnet2view.core.model.Fixture;
import de.exit.artnet2view.core.model.FixtureType;
import de.exit.artnet2view.core.model.TrussType;
import org.joml.Vector3f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Central library and GPU mesh cache for 3D Wavefront OBJ models of trusses and fixtures.
 * Falls back cleanly to procedural meshes when a fixture or truss type has no dedicated OBJ asset yet.
 */
public final class ModelLibrary {

    private static final Logger log = LoggerFactory.getLogger(ModelLibrary.class);
    private static final String MODELS_BASE_PATH = "/de/exit/artnet2view/models/";

    /**
     * Lens aperture parameters for full-face volumetric beam emission.
     *
     * @param topRadius   radius of the beam at the fixture lens in meters
     * @param lensOffsetY local Y offset of the front lens plane along -Y in meters
     */
    public record BeamOriginParams(float topRadius, float lensOffsetY) {
    }

    private final Map<TrussType, Mesh> trussMeshes = new EnumMap<>(TrussType.class);
    private final Map<String, Mesh> namedFixtureMeshes = new HashMap<>();
    private Mesh movingHeadBaseMesh;
    private Mesh movingHeadYokeMesh;
    private Mesh movingHeadHeadMesh;

    /**
     * Returns the cached OpenGL mesh for the given truss type.
     * Must be called on the active OpenGL context thread.
     *
     * @param type truss element type
     * @return GPU mesh
     */
    public Mesh getTrussMesh(TrussType type) {
        return trussMeshes.computeIfAbsent(type, t -> loadTrussMeshData(t).createMesh());
    }

    /**
     * Returns the cached OpenGL mesh for the given fixture (resolved by model name and type).
     * Must be called on the active OpenGL context thread.
     *
     * @param fixture fixture instance
     * @return GPU mesh
     */
    public Mesh getFixtureMesh(Fixture fixture) {
        String resource = resolveFixtureModelResource(fixture);
        String cacheKey = resource != null ? resource : "__FALLBACK_CUBE__";
        return namedFixtureMeshes.computeIfAbsent(cacheKey, k -> loadFixtureMeshData(fixture).createMesh());
    }

    /**
     * Returns the cached OpenGL mesh for the given fixture type.
     * Must be called on the active OpenGL context thread.
     *
     * @param type fixture type
     * @return GPU mesh
     */
    public Mesh getFixtureMesh(FixtureType type) {
        String resource = resolveFixtureModelResource(null, type);
        String cacheKey = resource != null ? resource : "__FALLBACK_CUBE__";
        return namedFixtureMeshes.computeIfAbsent(cacheKey, k -> loadFixtureMeshData(type).createMesh());
    }

    /**
     * Returns the cached OpenGL mesh for the static U'King ZQ02040 moving head base.
     * Must be called on the active OpenGL context thread.
     *
     * @return GPU mesh for moving head base
     */
    public Mesh getMovingHeadBaseMesh() {
        if (movingHeadBaseMesh == null) {
            movingHeadBaseMesh = loadMovingHeadBaseData().createMesh();
        }
        return movingHeadBaseMesh;
    }

    /**
     * Returns the cached OpenGL mesh for the Pan-rotating U'King ZQ02040 moving head yoke.
     * Must be called on the active OpenGL context thread.
     *
     * @return GPU mesh for moving head yoke
     */
    public Mesh getMovingHeadYokeMesh() {
        if (movingHeadYokeMesh == null) {
            movingHeadYokeMesh = loadMovingHeadYokeData().createMesh();
        }
        return movingHeadYokeMesh;
    }

    /**
     * Returns the cached OpenGL mesh for the Tilt-rotating U'King ZQ02040 moving head head.
     * Must be called on the active OpenGL context thread.
     *
     * @return GPU mesh for moving head head
     */
    public Mesh getMovingHeadHeadMesh() {
        if (movingHeadHeadMesh == null) {
            movingHeadHeadMesh = loadMovingHeadHeadData().createMesh();
        }
        return movingHeadHeadMesh;
    }

    /**
     * Releases all cached GPU meshes. Must be called on the active OpenGL context thread.
     */
    public void cleanup() {
        for (Mesh mesh : trussMeshes.values()) {
            mesh.cleanup();
        }
        trussMeshes.clear();

        for (Mesh mesh : namedFixtureMeshes.values()) {
            mesh.cleanup();
        }
        namedFixtureMeshes.clear();

        if (movingHeadBaseMesh != null) {
            movingHeadBaseMesh.cleanup();
            movingHeadBaseMesh = null;
        }
        if (movingHeadYokeMesh != null) {
            movingHeadYokeMesh.cleanup();
            movingHeadYokeMesh = null;
        }
        if (movingHeadHeadMesh != null) {
            movingHeadHeadMesh.cleanup();
            movingHeadHeadMesh = null;
        }
    }

    /**
     * Loads CPU-side mesh data for a truss type (from OBJ resource if available, otherwise procedural fallback).
     *
     * @param type truss element type
     * @return mesh data
     */
    public static ObjLoader.MeshData loadTrussMeshData(TrussType type) {
        String resourceName = switch (type) {
            case TRI_STRAIGHT_1M -> "truss_3pt_1m.obj";
            case TRI_STRAIGHT_2M -> "truss_3pt_2m.obj";
            case TRI_STRAIGHT_3M -> "truss_3pt_3m.obj";
            case TRI_CORNER_90 -> "truss_3pt_corner90.obj";
            default -> null;
        };

        if (resourceName != null) {
            ObjLoader.MeshData loaded = tryLoadObjResource(resourceName);
            if (loaded != null) {
                return loaded;
            }
        }
        return TrussMeshFactory.buildTrussMeshData(type);
    }

    /**
     * Resolves the OBJ filename for a fixture based on its model name and type.
     *
     * @param fixture fixture instance
     * @return OBJ resource filename, or {@code null} if no dedicated model exists
     */
    public static String resolveFixtureModelResource(Fixture fixture) {
        if (fixture == null) {
            return null;
        }
        return resolveFixtureModelResource(fixture.name(), fixture.type());
    }

    private static String resolveFixtureModelResource(String name, FixtureType type) {
        if (name != null) {
            String key = name.toLowerCase(Locale.ROOT).replaceAll("[\\s\\-_/]", "");
            if (key.contains("duoblind")) return "stairville_duoblind_200_ww.obj";
            if (key.contains("gigastrobe")) return "eurolight_dmx_gigastrobe.obj";
            if (key.contains("cobpar65")) return "involight_cobpar65t.obj";
            if (key.contains("cobpar70")) return "involight_cobpar70wh.obj";
            if (key.contains("cobpar90")) return "involight_cobpar90t_bk.obj";
            if (key.contains("cobpar100")) return "involight_cobpar100w.obj";
            if (key.contains("flatpro7")) return "cameo_flat_pro_7.obj";
        }
        if (type == FixtureType.LED_PAR) {
            return "cameo_flat_pro_7.obj";
        }
        return null;
    }

    /**
     * Loads CPU-side mesh data for a fixture (from OBJ resource if available, otherwise unit cube fallback).
     *
     * @param fixture fixture instance
     * @return mesh data
     */
    public static ObjLoader.MeshData loadFixtureMeshData(Fixture fixture) {
        String resourceName = resolveFixtureModelResource(fixture);
        if (resourceName != null) {
            ObjLoader.MeshData loaded = tryLoadObjResource(resourceName);
            if (loaded != null) {
                return loaded;
            }
        }
        return createFallbackCubeData();
    }

    /**
     * Loads CPU-side mesh data for a fixture type (from OBJ resource if available, otherwise unit cube fallback).
     *
     * @param type fixture type
     * @return mesh data
     */
    public static ObjLoader.MeshData loadFixtureMeshData(FixtureType type) {
        String resourceName = resolveFixtureModelResource(null, type);
        if (resourceName != null) {
            ObjLoader.MeshData loaded = tryLoadObjResource(resourceName);
            if (loaded != null) {
                return loaded;
            }
        }
        return createFallbackCubeData();
    }

    /**
     * Loads CPU-side mesh data for the U'King ZQ02040 moving head base.
     *
     * @return mesh data
     */
    public static ObjLoader.MeshData loadMovingHeadBaseData() {
        ObjLoader.MeshData loaded = tryLoadObjResource("uking_zq02040_base.obj");
        return loaded != null ? loaded : createFallbackCubeData();
    }

    /**
     * Loads CPU-side mesh data for the U'King ZQ02040 moving head yoke.
     *
     * @return mesh data
     */
    public static ObjLoader.MeshData loadMovingHeadYokeData() {
        ObjLoader.MeshData loaded = tryLoadObjResource("uking_zq02040_yoke.obj");
        return loaded != null ? loaded : createFallbackCubeData();
    }

    /**
     * Loads CPU-side mesh data for the U'King ZQ02040 moving head head.
     *
     * @return mesh data
     */
    public static ObjLoader.MeshData loadMovingHeadHeadData() {
        ObjLoader.MeshData loaded = tryLoadObjResource("uking_zq02040_head.obj");
        return loaded != null ? loaded : createFallbackCubeData();
    }

    /**
     * Returns the lens aperture radius and front lens offset for full-face beam emission.
     *
     * @param fixture fixture instance
     * @return beam origin parameters in meters
     */
    public static BeamOriginParams getBeamOriginParams(Fixture fixture) {
        if (fixture != null && fixture.type() != null && fixture.type().isMovingHead()) {
            return new BeamOriginParams(0.034f, -0.064f);
        }
        String resource = resolveFixtureModelResource(fixture);
        if (resource == null) {
            return new BeamOriginParams(0.080f, -0.150f);
        }
        return switch (resource) {
            case "cameo_flat_pro_7.obj" -> new BeamOriginParams(0.098f, -0.068f);
            case "involight_cobpar65t.obj" -> new BeamOriginParams(0.086f, -0.105f);
            case "involight_cobpar70wh.obj" -> new BeamOriginParams(0.088f, -0.110f);
            case "involight_cobpar90t_bk.obj" -> new BeamOriginParams(0.092f, -0.120f);
            case "involight_cobpar100w.obj" -> new BeamOriginParams(0.098f, -0.132f);
            case "stairville_duoblind_200_ww.obj" -> new BeamOriginParams(0.125f, -0.074f);
            case "eurolight_dmx_gigastrobe.obj" -> new BeamOriginParams(0.145f, -0.065f);
            default -> new BeamOriginParams(0.080f, -0.150f);
        };
    }

    /**
     * Returns the housing body color (RGB) for a fixture.
     * White-housing fixtures such as INVOLIGHT COBPAR70WH return off-white; standard fixtures return matte black.
     *
     * @param fixture fixture instance
     * @return RGB color vector (0.0 - 1.0)
     */
    public static Vector3f getFixtureBodyColor(Fixture fixture) {
        if (fixture != null && fixture.name() != null) {
            String key = fixture.name().toLowerCase(Locale.ROOT).replaceAll("[\\s\\-_/]", "");
            if (key.contains("cobpar70") || key.endsWith("70wh")) {
                return new Vector3f(0.88f, 0.88f, 0.90f);
            }
        }
        return new Vector3f(0.16f, 0.16f, 0.18f);
    }

    /**
     * Returns the uniform scale factor to apply to the model matrix for a given fixture.
     * Dedicated 1:1 meter OBJ models return {@code 1.0f}; placeholder cubes return {@code 0.32f}.
     *
     * @param fixture fixture instance
     * @return model scale factor
     */
    public static float getFixtureModelScale(Fixture fixture) {
        if (fixture == null) {
            return 0.32f;
        }
        if (resolveFixtureModelResource(fixture) != null || (fixture.type() != null && fixture.type().isMovingHead())) {
            return 1.0f;
        }
        return 0.32f;
    }

    /**
     * Returns the uniform scale factor to apply to the model matrix for a given fixture type.
     * Dedicated 1:1 meter OBJ models return {@code 1.0f}; placeholder cubes return {@code 0.32f}.
     *
     * @param type fixture type
     * @return model scale factor
     */
    public static float getFixtureModelScale(FixtureType type) {
        if (type == FixtureType.LED_PAR || (type != null && type.isMovingHead())) {
            return 1.0f;
        }
        return 0.32f;
    }

    private static ObjLoader.MeshData tryLoadObjResource(String filename) {
        String fullPath = MODELS_BASE_PATH + filename;
        try (InputStream in = ModelLibrary.class.getResourceAsStream(fullPath)) {
            if (in == null) {
                log.warn("OBJ resource not found on classpath: {}", fullPath);
                return null;
            }
            return ObjLoader.loadFromStream(in);
        } catch (IOException e) {
            log.warn("Failed to load OBJ resource {}: {}", fullPath, e.getMessage());
            return null;
        }
    }

    private static ObjLoader.MeshData createFallbackCubeData() {
        float[] vertices = {
                -0.5f, -0.5f,  0.5f,  0f,  0f,  1f,
                 0.5f, -0.5f,  0.5f,  0f,  0f,  1f,
                 0.5f,  0.5f,  0.5f,  0f,  0f,  1f,
                -0.5f,  0.5f,  0.5f,  0f,  0f,  1f,
                 0.5f, -0.5f, -0.5f,  0f,  0f, -1f,
                -0.5f, -0.5f, -0.5f,  0f,  0f, -1f,
                -0.5f,  0.5f, -0.5f,  0f,  0f, -1f,
                 0.5f,  0.5f, -0.5f,  0f,  0f, -1f,
                -0.5f,  0.5f,  0.5f,  0f,  1f,  0f,
                 0.5f,  0.5f,  0.5f,  0f,  1f,  0f,
                 0.5f,  0.5f, -0.5f,  0f,  1f,  0f,
                -0.5f,  0.5f, -0.5f,  0f,  1f,  0f,
                -0.5f, -0.5f, -0.5f,  0f, -1f,  0f,
                 0.5f, -0.5f, -0.5f,  0f, -1f,  0f,
                 0.5f, -0.5f,  0.5f,  0f, -1f,  0f,
                -0.5f, -0.5f,  0.5f,  0f, -1f,  0f,
                 0.5f, -0.5f,  0.5f,  1f,  0f,  0f,
                 0.5f, -0.5f, -0.5f,  1f,  0f,  0f,
                 0.5f,  0.5f, -0.5f,  1f,  0f,  0f,
                 0.5f,  0.5f,  0.5f,  1f,  0f,  0f,
                -0.5f, -0.5f, -0.5f, -1f,  0f,  0f,
                -0.5f, -0.5f,  0.5f, -1f,  0f,  0f,
                -0.5f,  0.5f,  0.5f, -1f,  0f,  0f,
                -0.5f,  0.5f, -0.5f, -1f,  0f,  0f
        };
        int[] indices = {
                0, 1, 2, 0, 2, 3,
                4, 5, 6, 4, 6, 7,
                8, 9, 10, 8, 10, 11,
                12, 13, 14, 12, 14, 15,
                16, 17, 18, 16, 18, 19,
                20, 21, 22, 20, 22, 23
        };
        return new ObjLoader.MeshData(vertices, indices);
    }
}
