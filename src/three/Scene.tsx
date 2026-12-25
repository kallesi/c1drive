import React, { useEffect, useMemo, useRef, useState } from 'react'
import { View, PanResponder } from 'react-native'
import {
  createRoot,
  extend,
  useFrame,
  useThree,
} from '@react-three/fiber/native'
import { GLView, ExpoWebGLRenderingContext } from 'expo-gl'
import * as T from 'three'
import { body, rim } from './packed'
import { useLive, save, useSettings } from '../store'
import { Button, ui, useScale, card } from '../components/ui'
import { Lite } from './Lite'
const presets = {
  Side: [0, 0.11],
  Top: [0, 1.565],
  Chase: [-Math.PI / 2, 0.32],
  Reset: [0.74, 0.19],
}
type Orbit = { yaw: number; pitch: number }
function World({ orbit, color }: { orbit: Orbit; color: string }) {
  const wheels = useRef<T.Group>(null),
    road = useRef<T.Group>(null)
  const paint = useSettings((x) => x.paint)
  const shell = useMemo(() => body(parseInt(paint.slice(1), 16)), [paint])
  const wheel = useMemo(() => rim(), [])
  const invalidate = useThree((x) => x.invalidate)
  useEffect(() => {
    let timer: ReturnType<typeof setTimeout>
    const refresh = () => {
      invalidate(1)
      timer = setTimeout(refresh, 40)
    }
    refresh()
    return () => clearTimeout(timer)
  }, [invalidate])
  const pos = useRef({ ...orbit })
  useFrame(({ camera, size }, dt) => {
    const c = pos.current
    c.yaw += (orbit.yaw - c.yaw) * 0.19
    c.pitch += (orbit.pitch - c.pitch) * 0.19
    const distance =
      7.2 * Math.max(0.68, size.height / size.width, Math.sin(c.pitch) * 0.98)
    camera.position.set(
      distance * Math.sin(c.yaw) * Math.cos(c.pitch),
      0.69 + distance * Math.sin(c.pitch),
      distance * Math.cos(c.yaw) * Math.cos(c.pitch),
    )
    camera.lookAt(0, 0.69, 0)
    const travel =
      (Math.min(dt, 0.1) * (useLive.getState().data.speed || 0)) / 3.6
    wheels.current?.children.forEach((w) => (w.rotation.z -= travel / 0.296))
    if (road.current)
      road.current.position.x = (road.current.position.x - travel * 0.17) % 1
  })
  return (
    <>
      <hemisphereLight args={['#f5fbff', '#6d839d', 1.8]} />
      <directionalLight position={[4, 6, 3]} intensity={2.25} />
      <directionalLight position={[-2, 2, -3]} color={color} intensity={3} />
      <group ref={road}>
        {[-1.28, 1.28].map((z) => (
          <mesh key={z} position={[0, 0.004, z]}>
            <boxGeometry args={[15, 0.004, 0.018]} />
            <meshBasicMaterial color={color} transparent opacity={0.14} />
          </mesh>
        ))}
      </group>
      <mesh
        rotation={[-Math.PI / 2, 0, 0]}
        position={[0, 0.012, 0]}
        scale={[3.3, 1.95, 1]}
      >
        <planeGeometry args={[2, 2]} />
        <shaderMaterial
          transparent
          depthWrite={false}
          uniforms={{ tint: { value: new T.Color(color) } }}
          vertexShader="varying vec2 p; void main(){p=uv*2.-1.;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}"
          fragmentShader="varying vec2 p; uniform vec3 tint; void main(){float r=length(p);gl_FragColor=vec4(tint,0.25*(1.-smoothstep(.2,1.,r)));}"
        />
      </mesh>
      <mesh
        position={[0, 0.02, 0]}
        rotation={[-Math.PI / 2, 0, 0]}
        scale={[2.06, 1.19, 1]}
      >
        <planeGeometry args={[2, 2]} />
        <shaderMaterial
          transparent
          depthWrite={false}
          vertexShader="varying vec2 p; void main(){p=uv*2.-1.;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}"
          fragmentShader="varying vec2 p;void main(){gl_FragColor=vec4(.008,.015,.033,.96*(1.-smoothstep(.59,1.,length(p))));}"
        />
      </mesh>
      <mesh geometry={shell}>
        <meshPhongMaterial
          vertexColors
          side={T.DoubleSide}
          specular="#77869a"
          shininess={22}
        />
      </mesh>
      <group ref={wheels}>
        {[-1.154, 1.185].flatMap((x) =>
          [-1, 1].map((z) => (
            <mesh
              key={x + ',' + z}
              position={[x, 0.3, 0.827 * z]}
              scale={[1, 1, z]}
              geometry={wheel}
            >
              <meshLambertMaterial side={T.DoubleSide} vertexColors />
            </mesh>
          )),
        )}
      </group>
      {[-1, 1].map((z) => (
        <mesh
          key={z}
          position={[0.579, 0.904, z * 0.842]}
          scale={[0.116, 0.065, 0.132]}
        >
          <sphereGeometry args={[1, 16, 10]} />
          <meshLambertMaterial color={paint} />
        </mesh>
      ))}
    </>
  )
}
class SafeGL extends React.Component<
  { children: React.ReactNode; color: string },
  { failed: boolean }
> {
  state = { failed: false }
  static getDerivedStateFromError() {
    return { failed: true }
  }
  componentDidCatch() {
    save({ lite: true })
  }
  render() {
    return this.state.failed ? (
      <Lite color={this.props.color} />
    ) : (
      this.props.children
    )
  }
}
export function Scene({ color }: { color: string }) {
  const s = useScale(),
    [view, set] = useState('Reset')
  const orbit = useRef({ yaw: 0.74, pitch: 0.19 }).current
  const pan = useMemo(() => {
    let start = { ...orbit }
    return PanResponder.create({
      onStartShouldSetPanResponder: () => true,
      onPanResponderGrant: () => {
        start = { ...orbit }
        set('')
      },
      onPanResponderMove: (_, g) => {
        orbit.yaw = start.yaw + g.dx * 0.012
        orbit.pitch = Math.max(
          0.06,
          Math.min(1.565, start.pitch + g.dy * 0.009),
        )
      },
    })
  }, [orbit])
  return (
    <SafeGL color={color}>
      <View style={ui.fill} {...pan.panHandlers}>
        <Studio orbit={orbit} color={color} />
      </View>
      <View style={[ui.row, ui.center, { gap: 6 * s, paddingBottom: 13 * s }]}>
        {(Object.keys(presets) as (keyof typeof presets)[]).map((k) => (
          <Button
            key={k}
            label={k}
            active={k === view}
            onPress={() => {
              ;[orbit.yaw, orbit.pitch] = presets[k]
              set(k)
            }}
          />
        ))}
      </View>
    </SafeGL>
  )
}

// Size the scene from the native drawing buffer.
// The SVG stays on screen until the first frame is presented.
extend(T)
function Studio({ orbit, color }: { orbit: Orbit; color: string }) {
  const [ready, show] = useState(false)
  const root = useRef<ReturnType<typeof createRoot>>()
  const mounted = useRef(true)
  useEffect(() => {
    mounted.current = true
    return () => {
      mounted.current = false
      root.current?.unmount()
      root.current = undefined
    }
  }, [])
  useEffect(() => {
    if (ready) return
    const expiry = setTimeout(() => save({ lite: true }), 30000)
    return () => clearTimeout(expiry)
  }, [ready])
  useEffect(() => {
    root.current?.render(<World orbit={orbit} color={color} />)
  }, [color, orbit])
  function start(gl: ExpoWebGLRenderingContext) {
    if (!mounted.current) return
    try {
      const width = gl.drawingBufferWidth,
        height = gl.drawingBufferHeight
      const canvas = {
        width,
        height,
        clientWidth: width,
        clientHeight: height,
        style: {},
        getContext: () => gl,
        addEventListener: () => {},
        removeEventListener: () => {},
        dispatchEvent: () => true,
      } as unknown as HTMLCanvasElement
      root.current?.unmount()
      const r = createRoot(canvas)
      root.current = r
      r.configure({
        size: { width, height, left: 0, top: 0 },
        dpr: 1,
        frameloop: 'demand',
        gl: { alpha: true, antialias: false },
        camera: { fov: 32, near: 0.1, far: 65 },
        onCreated(state) {
          state.gl.setClearColor(0, 0)
          let first = true
          const draw = state.gl.render.bind(state.gl)
          state.gl.render = (scene, camera) => {
            if (!mounted.current) return
            try {
              draw(scene, camera)
              gl.endFrameEXP()
              if (first) {
                first = false
                show(true)
              }
            } catch {
              save({ lite: true })
            }
          }
        },
      })
      r.render(<World orbit={orbit} color={color} />)
    } catch {
      save({ lite: true })
    }
  }
  return (
    <View style={ui.fill} pointerEvents="none" collapsable={false}>
      <GLView
        style={{ position: 'absolute', top: 0, bottom: 0, left: 0, right: 0 }}
        msaaSamples={0}
        onContextCreate={start}
      />
      {!ready && <Lite color={color} />}
    </View>
  )
}
