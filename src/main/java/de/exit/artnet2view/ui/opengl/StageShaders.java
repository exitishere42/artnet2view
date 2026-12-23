package de.exit.artnet2view.ui.opengl;

/**
 * GLSL Shader source codes for the OpenGL 3D stage visualizer.
 */
public final class StageShaders {

    private StageShaders() {
    }

    public static final String FLOOR_VERTEX_SHADER = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            
            uniform mat4 uModel;
            uniform mat4 uView;
            uniform mat4 uProjection;
            
            out vec3 FragPos;
            out vec3 Normal;
            
            void main() {
                FragPos = vec3(uModel * vec4(aPos, 1.0));
                Normal = mat3(transpose(inverse(uModel))) * aNormal;
                gl_Position = uProjection * uView * vec4(FragPos, 1.0);
            }
            """;

    public static final String FLOOR_FRAGMENT_SHADER = """
            #version 330 core
            out vec4 FragColor;
            
            in vec3 FragPos;
            in vec3 Normal;
            
            struct SpotLight {
                vec3 position;
                vec3 direction;
                vec3 color;
                float intensity;
                float innerCutoff;
                float outerCutoff;
                float range;
            };
            
            #define MAX_SPOTLIGHTS 64
            uniform int uNumSpotlights;
            uniform SpotLight uSpotlights[MAX_SPOTLIGHTS];
            uniform vec3 uViewPos;
            uniform vec3 uBaseColor;
            
            void main() {
                vec3 norm = normalize(Normal);
                vec3 viewDir = normalize(uViewPos - FragPos);
                
                vec3 ambient = 0.06 * uBaseColor;
                vec3 totalDiffuse = vec3(0.0);
                vec3 totalSpecular = vec3(0.0);
                
                for (int i = 0; i < uNumSpotlights; i++) {
                    if (uSpotlights[i].intensity <= 0.002) continue;
                    
                    vec3 lightDir = normalize(uSpotlights[i].position - FragPos);
                    float dist = length(uSpotlights[i].position - FragPos);
                    
                    float theta = dot(lightDir, normalize(-uSpotlights[i].direction));
                    float spotFactor = smoothstep(uSpotlights[i].outerCutoff, uSpotlights[i].innerCutoff, theta);
                    spotFactor = spotFactor * spotFactor;
                    
                    if (spotFactor > 0.0 && dist < uSpotlights[i].range) {
                        float rangeFade = clamp(1.0 - (dist / uSpotlights[i].range), 0.0, 1.0);
                        float atten = (rangeFade * rangeFade) / (1.0 + 0.045 * dist * dist);
                        
                        float diff = max(dot(norm, lightDir), 0.0);
                        vec3 diffuse = diff * uSpotlights[i].color * (uSpotlights[i].intensity * 1.35) * atten * spotFactor;
                        
                        vec3 halfwayDir = normalize(lightDir + viewDir);
                        float spec = pow(max(dot(norm, halfwayDir), 0.0), 32.0);
                        vec3 specular = spec * uSpotlights[i].color * (uSpotlights[i].intensity * 0.6) * atten * spotFactor;
                        
                        totalDiffuse += diffuse;
                        totalSpecular += specular;
                    }
                }
                
                vec3 result = ambient + (totalDiffuse * uBaseColor * 1.35) + (totalSpecular * 0.25);
                // ACES Filmic Tone Mapping + Gamma Correction
                vec3 x = result;
                vec3 acesFilm = clamp((x * (2.51 * x + 0.03)) / (x * (2.43 * x + 0.59) + 0.14), 0.0, 1.0);
                result = pow(acesFilm, vec3(1.0 / 2.2));
                FragColor = vec4(result, 1.0);
            }
            """;

    public static final String SOLID_VERTEX_SHADER = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            
            uniform mat4 uModel;
            uniform mat4 uView;
            uniform mat4 uProjection;
            
            out vec3 FragPos;
            out vec3 Normal;
            
            void main() {
                FragPos = vec3(uModel * vec4(aPos, 1.0));
                Normal = mat3(transpose(inverse(uModel))) * aNormal;
                gl_Position = uProjection * uView * vec4(FragPos, 1.0);
            }
            """;

    public static final String SOLID_FRAGMENT_SHADER = """
            #version 330 core
            out vec4 FragColor;
            
            in vec3 FragPos;
            in vec3 Normal;
            
            uniform vec3 uColor;
            
            void main() {
                vec3 norm = normalize(Normal);
                vec3 lightDir = normalize(vec3(0.4, 0.9, 0.6));
                float diff = max(dot(norm, lightDir), 0.0);
                vec3 ambient = vec3(0.28) * uColor;
                vec3 diffuse = diff * vec3(0.72) * uColor;
                FragColor = vec4(ambient + diffuse, 1.0);
            }
            """;

    public static final String BEAM_VERTEX_SHADER = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            
            uniform mat4 uModel;
            uniform mat4 uView;
            uniform mat4 uProjection;
            uniform float uTopRadius;
            uniform float uBottomRadius;
            uniform float uBeamLength;
            uniform float uLensOffsetY;
            
            out vec3 LocalPos;
            out vec3 WorldPos;
            out vec3 Normal;
            
            void main() {
                float t = clamp(-aPos.y, 0.0, 1.0);
                float radius = mix(uTopRadius, uBottomRadius, t);
                vec3 scaledPos = vec3(
                    aPos.x * radius,
                    uLensOffsetY + aPos.y * uBeamLength,
                    aPos.z * radius
                );
                LocalPos = aPos;
                WorldPos = vec3(uModel * vec4(scaledPos, 1.0));
                Normal = mat3(transpose(inverse(uModel))) * aNormal;
                gl_Position = uProjection * uView * vec4(WorldPos, 1.0);
            }
            """;

    public static final String BEAM_FRAGMENT_SHADER = """
            #version 330 core
            out vec4 FragColor;
            
            in vec3 LocalPos;
            in vec3 WorldPos;
            in vec3 Normal;
            
            uniform vec3 uColor;
            uniform float uIntensity;
            uniform float uBeamLength;
            uniform float uHazeDensity;
            uniform vec3 uViewPos;
            
            void main() {
                if (WorldPos.y < 0.0) {
                    discard;
                }
                float t = clamp(-LocalPos.y, 0.0, 1.0);
                float lengthFade = (1.0 - t * 0.65) * smoothstep(0.0, 0.04, t);
                
                vec3 viewDir = normalize(uViewPos - WorldPos);
                vec3 norm = normalize(Normal);
                float facing = abs(dot(viewDir, norm));
                float softEdge = pow(facing, 1.8);
                float coreGlow = pow(facing, 5.0) * 0.65;
                float beamProfile = softEdge + coreGlow;
                
                float hazeFactor = clamp(uHazeDensity, 0.0, 1.0) * 0.48;
                float lowDimmerFade = smoothstep(0.06, 0.22, uIntensity);
                float alpha = beamProfile * lengthFade * uIntensity * lowDimmerFade * hazeFactor;
                alpha = clamp(alpha, 0.0, 0.85);
                
                FragColor = vec4(uColor * alpha, alpha);
            }
            """;

    public static final String SPOT_DISC_VERTEX_SHADER = """
            #version 330 core
            layout(location = 0) in vec3 aPos;
            layout(location = 1) in vec3 aNormal;
            
            uniform mat4 uModel;
            uniform mat4 uView;
            uniform mat4 uProjection;
            
            out vec3 LocalPos;
            
            void main() {
                LocalPos = aPos;
                gl_Position = uProjection * uView * uModel * vec4(aPos, 1.0);
            }
            """;

    public static final String SPOT_DISC_FRAGMENT_SHADER = """
            #version 330 core
            out vec4 FragColor;
            
            in vec3 LocalPos;
            
            uniform vec3 uColor;
            uniform float uIntensity;
            
            void main() {
                float dist = length(vec2(LocalPos.x, LocalPos.z));
                if (dist > 1.0) discard;
                
                float spot = smoothstep(1.0, 0.0, dist);
                float alpha = spot * uIntensity * 0.85;
                FragColor = vec4(uColor * alpha, alpha);
            }
            """;
}
