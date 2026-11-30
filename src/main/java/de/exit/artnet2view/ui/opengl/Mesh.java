package de.exit.artnet2view.ui.opengl;

import org.lwjgl.system.MemoryStack;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;

/**
 * Encapsulates an OpenGL Vertex Array Object (VAO) with associated Vertex and Element Buffer Objects.
 */
public class Mesh {

    private final int vaoId;
    private final int vboId;
    private final int eboId;
    private final int vertexCount;
    private final boolean isIndexed;

    /**
     * Constructs indexed mesh with positions (3f) and normals (3f).
     *
     * @param vertices interleaved vertex data (pos.x, pos.y, pos.z, norm.x, norm.y, norm.z)
     * @param indices index buffer
     */
    public Mesh(float[] vertices, int[] indices) {
        this.isIndexed = true;
        this.vertexCount = indices.length;

        this.vaoId = glGenVertexArrays();
        this.vboId = glGenBuffers();
        this.eboId = glGenBuffers();

        glBindVertexArray(vaoId);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer vBuffer = stack.mallocFloat(vertices.length);
            vBuffer.put(vertices).flip();

            glBindBuffer(GL_ARRAY_BUFFER, vboId);
            glBufferData(GL_ARRAY_BUFFER, vBuffer, GL_STATIC_DRAW);

            IntBuffer iBuffer = stack.mallocInt(indices.length);
            iBuffer.put(indices).flip();

            glBindBuffer(GL_ELEMENT_ARRAY_BUFFER, eboId);
            glBufferData(GL_ELEMENT_ARRAY_BUFFER, iBuffer, GL_STATIC_DRAW);

            // Stride: 6 floats (3 pos + 3 norm) = 24 bytes
            int stride = 6 * Float.BYTES;

            // Position attribute (layout location 0)
            glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0);
            glEnableVertexAttribArray(0);

            // Normal attribute (layout location 1)
            glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, 3 * Float.BYTES);
            glEnableVertexAttribArray(1);
        }

        glBindVertexArray(0);
    }

    /**
     * Constructs unindexed mesh (draw arrays).
     *
     * @param vertices vertex buffer
     * @param strideFloats number of floats per vertex
     */
    public Mesh(float[] vertices, int strideFloats) {
        this.isIndexed = false;
        this.vertexCount = vertices.length / strideFloats;
        this.eboId = 0;

        this.vaoId = glGenVertexArrays();
        this.vboId = glGenBuffers();

        glBindVertexArray(vaoId);

        try (MemoryStack stack = MemoryStack.stackPush()) {
            FloatBuffer vBuffer = stack.mallocFloat(vertices.length);
            vBuffer.put(vertices).flip();

            glBindBuffer(GL_ARRAY_BUFFER, vboId);
            glBufferData(GL_ARRAY_BUFFER, vBuffer, GL_STATIC_DRAW);

            int stride = strideFloats * Float.BYTES;
            // Position (location 0)
            glVertexAttribPointer(0, 3, GL_FLOAT, false, stride, 0);
            glEnableVertexAttribArray(0);

            if (strideFloats >= 6) {
                // Normal (location 1)
                glVertexAttribPointer(1, 3, GL_FLOAT, false, stride, 3 * Float.BYTES);
                glEnableVertexAttribArray(1);
            }
        }

        glBindVertexArray(0);
    }

    /**
     * Draws the mesh using active shader program.
     */
    public void render() {
        glBindVertexArray(vaoId);
        if (isIndexed) {
            glDrawElements(GL_TRIANGLES, vertexCount, GL_UNSIGNED_INT, 0);
        } else {
            glDrawArrays(GL_TRIANGLES, 0, vertexCount);
        }
        glBindVertexArray(0);
    }

    /**
     * Frees GPU buffer resources.
     */
    public void cleanup() {
        glDeleteVertexArrays(vaoId);
        glDeleteBuffers(vboId);
        if (eboId != 0) {
            glDeleteBuffers(eboId);
        }
    }

    public int getVertexCount() {
        return vertexCount;
    }
}
