package de.exit.artnet2view.ui.opengl;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.FloatBuffer;

import static org.lwjgl.opengl.GL20.*;

/**
 * Encapsulates an OpenGL 3.3 Core Profile Shader Program with vertex and fragment stages.
 * Provides type-safe uniform upload methods using JOML vectors and matrices.
 */
public class Shader {

    private static final Logger log = LoggerFactory.getLogger(Shader.class);

    private final int programId;

    /**
     * Compiles and links vertex and fragment GLSL shaders into an OpenGL program.
     *
     * @param vertexSrc vertex shader GLSL source
     * @param fragmentSrc fragment shader GLSL source
     */
    public Shader(String vertexSrc, String fragmentSrc) {
        int vertexShader = compileShader(GL_VERTEX_SHADER, vertexSrc);
        int fragmentShader = compileShader(GL_FRAGMENT_SHADER, fragmentSrc);

        this.programId = glCreateProgram();
        glAttachShader(programId, vertexShader);
        glAttachShader(programId, fragmentShader);
        glLinkProgram(programId);

        if (glGetProgrami(programId, GL_LINK_STATUS) == GL_FALSE) {
            String error = glGetProgramInfoLog(programId, 1024);
            glDeleteShader(vertexShader);
            glDeleteShader(fragmentShader);
            throw new RuntimeException("Failed to link shader program:\n" + error);
        }

        glDeleteShader(vertexShader);
        glDeleteShader(fragmentShader);
    }

    private static int compileShader(int type, String source) {
        int shader = glCreateShader(type);
        glShaderSource(shader, source);
        glCompileShader(shader);

        if (glGetShaderi(shader, GL_COMPILE_STATUS) == GL_FALSE) {
            String error = glGetShaderInfoLog(shader, 1024);
            glDeleteShader(shader);
            String typeName = type == GL_VERTEX_SHADER ? "VERTEX" : "FRAGMENT";
            throw new RuntimeException("Failed to compile " + typeName + " shader:\n" + error);
        }
        return shader;
    }

    /**
     * Binds this shader program for subsequent draw calls.
     */
    public void use() {
        glUseProgram(programId);
    }

    /**
     * Unbinds active shader program.
     */
    public void unbind() {
        glUseProgram(0);
    }

    public void setUniform(String name, boolean value) {
        glUniform1i(getUniformLocation(name), value ? 1 : 0);
    }

    public void setUniform(String name, int value) {
        glUniform1i(getUniformLocation(name), value);
    }

    public void setUniform(String name, float value) {
        glUniform1f(getUniformLocation(name), value);
    }

    public void setUniform(String name, Vector3f vec) {
        glUniform3f(getUniformLocation(name), vec.x, vec.y, vec.z);
    }

    public void setUniform(String name, float x, float y, float z) {
        glUniform3f(getUniformLocation(name), x, y, z);
    }

    public void setUniform(String name, Vector4f vec) {
        glUniform4f(getUniformLocation(name), vec.x, vec.y, vec.z, vec.w);
    }

    public void setUniform(String name, float x, float y, float z, float w) {
        glUniform4f(getUniformLocation(name), x, y, z, w);
    }

    public void setUniform(String name, Matrix4f mat) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer buffer = stack.mallocFloat(16);
            mat.get(buffer);
            glUniformMatrix4fv(getUniformLocation(name), false, buffer);
        }
    }

    private int getUniformLocation(String name) {
        return glGetUniformLocation(programId, name);
    }

    /**
     * Releases the shader program from OpenGL memory.
     */
    public void cleanup() {
        glDeleteProgram(programId);
    }

    public int getProgramId() {
        return programId;
    }
}
