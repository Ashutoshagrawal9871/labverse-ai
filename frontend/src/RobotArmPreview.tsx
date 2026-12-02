import { useEffect, useRef, useState } from "react";
import * as THREE from "three";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";
import { RobotArmDesignParameters, RobotArmSample } from "./lib/api";

type Props = {
  parameters: RobotArmDesignParameters;
  sample: RobotArmSample | null;
  exploded: boolean;
};

function addSegment(
  group: THREE.Group,
  start: THREE.Vector3,
  end: THREE.Vector3,
  radius: number,
  material: THREE.Material,
  depthOffset = 0,
) {
  const direction = end.clone().sub(start);
  const mesh = new THREE.Mesh(
    new THREE.CylinderGeometry(radius, radius, direction.length(), 20),
    material,
  );
  mesh.position.copy(start.clone().add(end).multiplyScalar(0.5));
  mesh.position.z += depthOffset;
  mesh.quaternion.setFromUnitVectors(new THREE.Vector3(0, 1, 0), direction.normalize());
  mesh.castShadow = true;
  mesh.receiveShadow = true;
  group.add(mesh);
}

function clearGroup(group: THREE.Group) {
  group.traverse((object) => {
    if (!(object instanceof THREE.Mesh)) return;
    object.geometry.dispose();
    const materials = Array.isArray(object.material) ? object.material : [object.material];
    materials.forEach((material) => material.dispose());
  });
  group.clear();
}

export default function RobotArmPreview({ parameters, sample, exploded }: Props) {
  const hostRef = useRef<HTMLDivElement>(null);
  const groupRef = useRef<THREE.Group | null>(null);
  const [unavailable, setUnavailable] = useState(false);

  useEffect(() => {
    const host = hostRef.current;
    if (!host) return;

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({ antialias: true, alpha: true });
    } catch {
      setUnavailable(true);
      return;
    }

    const scene = new THREE.Scene();
    scene.background = new THREE.Color("#f7f8f3");
    const camera = new THREE.PerspectiveCamera(38, 1, 0.01, 20);
    camera.position.set(0.8, 0.6, 1.3);
    renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
    renderer.shadowMap.enabled = true;
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    host.appendChild(renderer.domElement);

    scene.add(new THREE.HemisphereLight(0xffffff, 0x87917d, 2.2));
    const keyLight = new THREE.DirectionalLight(0xffffff, 2.2);
    keyLight.position.set(1, 1.5, 1.2);
    keyLight.castShadow = true;
    scene.add(keyLight);

    const grid = new THREE.GridHelper(1.6, 16, 0x9cae98, 0xd7ded3);
    scene.add(grid);
    const robotGroup = new THREE.Group();
    scene.add(robotGroup);
    groupRef.current = robotGroup;
    const controls = new OrbitControls(camera, renderer.domElement);
    controls.enableDamping = true;
    controls.target.set(0.3, 0.3, 0);

    const resize = () => {
      const width = Math.max(host.clientWidth, 320);
      const height = 340;
      renderer.setSize(width, height, false);
      camera.aspect = width / height;
      camera.updateProjectionMatrix();
    };
    resize();
    const resizeObserver = new ResizeObserver(resize);
    resizeObserver.observe(host);

    let frame = 0;
    const render = () => {
      controls.update();
      renderer.render(scene, camera);
      frame = window.requestAnimationFrame(render);
    };
    render();

    return () => {
      window.cancelAnimationFrame(frame);
      resizeObserver.disconnect();
      controls.dispose();
      renderer.dispose();
      groupRef.current = null;
      host.replaceChildren();
    };
  }, []);

  useEffect(() => {
    const group = groupRef.current;
    if (!group) return;
    clearGroup(group);

    const upperLength = parameters.upperArmLengthMm / 1_000;
    const forearmLength = parameters.forearmLengthMm / 1_000;
    const shoulderAngle = THREE.MathUtils.degToRad(sample?.shoulderAngleDegrees ?? 25);
    const elbowAngle = THREE.MathUtils.degToRad(sample?.elbowAngleDegrees ?? 100);
    const shoulder = new THREE.Vector3(0, 0.07, 0);
    const elbow = new THREE.Vector3(
      upperLength * Math.cos(shoulderAngle),
      0.07 + upperLength * Math.sin(shoulderAngle),
      0,
    );
    const wrist = new THREE.Vector3(
      elbow.x + forearmLength * Math.cos(shoulderAngle + elbowAngle),
      elbow.y + forearmLength * Math.sin(shoulderAngle + elbowAngle),
      0,
    );
    const steel = new THREE.MeshStandardMaterial({ color: "#b8c5bb", metalness: 0.62, roughness: 0.32 });
    const linkMaterial = new THREE.MeshStandardMaterial({ color: "#52765d", metalness: 0.25, roughness: 0.42 });
    const jointMaterial = new THREE.MeshStandardMaterial({ color: "#dcaa53", metalness: 0.42, roughness: 0.3 });
    const darkMaterial = new THREE.MeshStandardMaterial({ color: "#293d31", roughness: 0.5 });

    const base = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.13, 0.07, 32), steel);
    base.position.y = 0.035;
    base.castShadow = true;
    group.add(base);

    const upperOffset = exploded ? -0.07 : 0;
    const forearmOffset = exploded ? 0.07 : 0;
    addSegment(group, shoulder, elbow, 0.035, linkMaterial, upperOffset);
    addSegment(group, elbow, wrist, 0.027, linkMaterial, forearmOffset);

    for (const point of [shoulder, elbow, wrist]) {
      const joint = new THREE.Mesh(new THREE.SphereGeometry(0.045, 20, 16), jointMaterial);
      joint.position.copy(point);
      joint.castShadow = true;
      group.add(joint);
    }
    const gripperOpening = parameters.gripperOpeningMm / 2_000;
    for (const side of [-1, 1]) {
      const finger = new THREE.Mesh(new THREE.BoxGeometry(0.018, 0.11, 0.022), darkMaterial);
      finger.position.set(wrist.x, wrist.y - 0.055, side * gripperOpening / 2);
      finger.castShadow = true;
      group.add(finger);
    }
    const gripperBridge = new THREE.Mesh(new THREE.BoxGeometry(0.04, 0.035, 0.035), steel);
    gripperBridge.position.set(wrist.x, wrist.y + 0.005, 0);
    group.add(gripperBridge);
  }, [exploded, parameters, sample]);

  return (
    <div className="overflow-hidden rounded-2xl border border-[#e2e8e1] bg-[#f7f8f3]">
      {unavailable ? (
        <p className="p-6 text-sm text-slate-600">WebGL is unavailable in this browser, so the 3D preview cannot be shown.</p>
      ) : (
        <div aria-label="Interactive 3D conceptual robot arm preview" className="min-h-[340px]" ref={hostRef} />
      )}
    </div>
  );
}
