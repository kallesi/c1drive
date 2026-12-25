import * as T from 'three'

// Render linear RGB into a larger color/depth target. Average in linear
// light, then convert back to the display's sRGB output on the final pass.
export function supersample(
  renderer: T.WebGLRenderer,
  width: number,
  height: number,
  factor: number,
) {
  const target = new T.WebGLRenderTarget(
    Math.round(width * factor),
    Math.round(height * factor),
    {
      depthBuffer: true,
      stencilBuffer: false,
      minFilter: T.LinearFilter,
      magFilter: T.LinearFilter,
      generateMipmaps: false,
    },
  )
  const pass = new T.Scene()
  const camera = new T.Camera()
  const plane = new T.PlaneGeometry(2, 2)
  const material = new T.ShaderMaterial({
    uniforms: {
      sourceImage: { value: target.texture },
      stepUV: { value: new T.Vector2(0.25 / width, 0.25 / height) },
    },
    depthTest: false,
    depthWrite: false,
    blending: T.NoBlending,
    vertexShader: `varying vec2 coord;
    void main(){coord=uv; gl_Position=vec4(position.xy,0.,1.);}`,
    fragmentShader: `uniform sampler2D sourceImage;
    uniform vec2 stepUV;
    varying vec2 coord;
    void main(){
      vec2 b=vec2(stepUV.x,-stepUV.y);
      vec4 c=.25*(texture2D(sourceImage,coord-stepUV)+texture2D(sourceImage,coord+stepUV)
        +texture2D(sourceImage,coord-b)+texture2D(sourceImage,coord+b));
      gl_FragColor=vec4(c.rgb/max(.001,c.a),c.a);
      #include <colorspace_fragment>
      gl_FragColor.rgb*=c.a;
    }`,
  })
  const quad = new T.Mesh(plane, material)
  quad.frustumCulled = false
  pass.add(quad)
  const draw = renderer.render.bind(renderer)
  return {
    draw(scene: T.Object3D, eye: T.Camera) {
      try {
        renderer.setRenderTarget(target)
        draw(scene, eye)
      } finally {
        renderer.setRenderTarget(null)
      }
      draw(pass, camera)
    },
    dispose() {
      target.dispose()
      material.dispose()
      plane.dispose()
    },
  }
}
