import React, { useEffect, useMemo, useRef, useState } from 'react'
import { View, PanResponder, requireNativeComponent, ViewProps } from 'react-native'
import {
  createRoot,
  extend,
  useFrame,
  useThree,
} from '@react-three/fiber/native'
import { GLView, ExpoWebGLRenderingContext } from 'expo-gl'
import * as T from 'three'
import { supersample } from './resolve'
import { renderScale } from '../utils/resolution'
import { body, rim, lenses } from './model'
import { useLive, save, useSettings } from '../store'
import { Button, ui, useScale, card } from '../components/ui'
import { Lite } from './Lite'
const SoftwareCar = requireNativeComponent<ViewProps & {pose:string}>('C1SoftwareCar')
function Compatible({orbit}: {orbit:Orbit}) {
  const {vehicle, doors, paint} = useSettings()
  return <SoftwareCar pointerEvents="none" style={ui.fill}
    pose={[orbit.yaw,orbit.pitch,vehicle,doors,paint].join(',')} />
}
const presets = {
  Side: [0, 0.034],
  Top: [0, 1.565],
  Chase: [-Math.PI / 2, 0.32],
  Reset: [0.535, 0.165],
}
type Orbit = { yaw: number; pitch: number }
function World({ orbit, color }: { orbit: Orbit; color: string }) {
  const wheels = useRef<T.Group>(null),
    road = useRef<T.Group>(null)
  const paint = useSettings((x) => x.paint)
  const vehicle = useSettings((x) => x.vehicle)
  const doors = useSettings((x) => x.doors)
  const shell = useMemo(
    () => body(parseInt(paint.slice(1), 16), vehicle, doors),
    [paint, vehicle, doors],
  )
  const glass = useMemo(() => lenses(), [])
  const wheel = useMemo(() => rim(), [])
  const pos = useRef({ ...orbit })
  const invalidate = useThree((x) => x.invalidate)
  useEffect(() => {
    let timer: ReturnType<typeof setTimeout>
    let first = true
    const refresh = () => {
      // Only submit frames for motion, camera easing or the initial draw.
      const moving = !!useLive.getState().data.speed
      const rotating =
        Math.abs(pos.current.yaw - orbit.yaw) +
          Math.abs(pos.current.pitch - orbit.pitch) >
        0.0005
      if (first || moving || rotating) invalidate(1)
      first = false
      timer = setTimeout(refresh, 40)
    }
    refresh()
    return () => clearTimeout(timer)
  }, [invalidate, orbit, shell, color])
  useFrame(({ camera, size }, dt) => {
    const c = pos.current
    c.yaw += (orbit.yaw - c.yaw) * 0.19
    c.pitch += (orbit.pitch - c.pitch) * 0.19
    const distance =
      11.7 * Math.max(0.68, size.height / size.width, Math.sin(c.pitch) * 0.98)
    camera.position.set(
      distance * Math.sin(c.yaw) * Math.cos(c.pitch),
      0.69 + distance * Math.sin(c.pitch),
      distance * Math.cos(c.yaw) * Math.cos(c.pitch),
    )
    camera.lookAt(0, 0.69, 0)
    const travel =
      (Math.min(dt, 0.1) * (useLive.getState().data.speed || 0)) / 3.6
    wheels.current?.children.forEach((w) => (w.rotation.z -= travel / 0.293))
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
      <mesh geometry={glass}>
        <meshPhongMaterial
          color="#dcefff"
          transparent
          opacity={0.29}
          depthWrite={false}
          specular="#ffffff"
          shininess={52}
          side={T.DoubleSide}
        />
      </mesh>
      <group ref={wheels}>
        {[-1.317, 1.104].flatMap((x) =>
          [-1, 1].map((z) => (
            <mesh
              key={x + ',' + z}
              position={[x, 0.293, 0.697 * z]}
              scale={[1.065, 1.065, z]}
              geometry={wheel}
            >
              <meshLambertMaterial side={T.DoubleSide} vertexColors />
            </mesh>
          )),
        )}
      </group>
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
    save({ software: true })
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
  const software = useSettings(x=>x.software)
  const [,refresh] = useState(0)
  const orbit = useRef({ yaw: 0.535, pitch: 0.165 }).current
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
        if (software) refresh(n=>n+1)
      },
    })
  }, [orbit,software])
  return (
    <SafeGL key={String(software)} color={color}>
      <View style={ui.fill} {...pan.panHandlers}>
        {software ? <Compatible orbit={orbit}/> : <Studio orbit={orbit} color={color} />}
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
  const high = useSettings((x) => x.high)
  const aa = useRef<ReturnType<typeof supersample>>()
  const presented = useRef(false)
  const [ready, show] = useState(false)
  const root = useRef<ReturnType<typeof createRoot>>()
  const mounted = useRef(true)
  useEffect(() => {
    mounted.current = true
    return () => {
      mounted.current = false
      aa.current?.dispose()
      aa.current = undefined
      root.current?.unmount()
      root.current = undefined
    }
  }, [])
  useEffect(() => {
    if (ready) return
    const expiry = setTimeout(() => {
      if (!presented.current) save({ software: true })
    }, 12000)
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
      aa.current?.dispose()
      aa.current = undefined
      root.current?.unmount()
      const r = createRoot(canvas)
      root.current = r
      r.configure({
        size: { width, height, left: 0, top: 0 },
        dpr: 1,
        frameloop: 'demand',
        gl: { alpha: true, antialias: false },
        camera: { fov: 19, near: 0.1, far: 65 },
        onCreated(state) {
          state.gl.setClearColor(0, 0)
          const factor = renderScale(width, height, high)
          if (factor > 1)
            aa.current = supersample(state.gl, width, height, factor)
          let first = true
          const draw = state.gl.render.bind(state.gl)
          state.gl.render = (scene, camera) => {
            if (!mounted.current) return
            try {
              if (aa.current) {
                try {
                  aa.current.draw(scene, camera)
                } catch {
                  aa.current.dispose()
                  aa.current = undefined
                  draw(scene, camera)
                }
              } else draw(scene, camera)
              gl.endFrameEXP()
              if (first) {
                presented.current = true
                first = false
                show(true)
              }
            } catch {
              save({ software: true })
            }
          }
        },
      })
      r.render(<World orbit={orbit} color={color} />)
    } catch {
      save({ software: true })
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
