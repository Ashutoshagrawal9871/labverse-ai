import { FormEvent, useCallback, useEffect, useRef, useState } from "react";
import * as THREE from "three";
import { OrbitControls } from "three/addons/controls/OrbitControls.js";
import {
  getUniverseRun,
  listUniverseRuns,
  runUniverseSimulation,
  UniverseBody,
  UniverseRun,
  UniverseRunSummary,
  UniverseSample,
} from "./lib/api";

type Props = {
  projectId: string;
  experimentId: string;
  experimentRevision: number;
  readOnly: boolean;
};

const initialBodies: UniverseBody[] = [
  {
    name: "Primary",
    massSolar: 1,
    positionXAu: 0,
    positionYAu: 0,
    positionZAu: 0,
    velocityXAuPerYear: 0,
    velocityYAuPerYear: 0,
    velocityZAuPerYear: 0,
  },
  {
    name: "Orbiting body",
    massSolar: 0.000003,
    positionXAu: 1,
    positionYAu: 0,
    positionZAu: 0,
    velocityXAuPerYear: 0,
    velocityYAuPerYear: 0,
    velocityZAuPerYear: 2 * Math.PI,
  },
];

const colors = [0xffc857, 0x68b8ff, 0xff7a70, 0xb48cff, 0x63d6b3, 0xffa45b, 0x91a7ff, 0xd7e16e];

function number(value: number, digits = 3): string {
  return new Intl.NumberFormat(undefined, { maximumFractionDigits: digits }).format(value);
}

export default function UniverseSimulator({
  projectId,
  experimentId,
  experimentRevision,
  readOnly,
}: Props) {
  const [bodies, setBodies] = useState<UniverseBody[]>(initialBodies);
  const [durationYears, setDurationYears] = useState(1);
  const [timeStepYears, setTimeStepYears] = useState(0.001);
  const [runs, setRuns] = useState<UniverseRunSummary[]>([]);
  const [selectedRun, setSelectedRun] = useState<UniverseRun | null>(null);
  const [selectedBodyIndex, setSelectedBodyIndex] = useState(0);
  const [sampleIndex, setSampleIndex] = useState(0);
  const [playing, setPlaying] = useState(false);
  const [loading, setLoading] = useState(true);
  const [running, setRunning] = useState(false);
  const [error, setError] = useState("");
  const playbackIndexRef = useRef(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    listUniverseRuns(projectId, experimentId)
      .then((result) => {
        if (active) setRuns(result);
      })
      .catch((reason: unknown) => {
        if (active) setError(reason instanceof Error ? reason.message : "Couldn't load universe run history.");
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [projectId, experimentId]);

  useEffect(() => {
    playbackIndexRef.current = sampleIndex;
  }, [sampleIndex]);

  useEffect(() => {
    if (!playing || !selectedRun) return;
    const lastIndex = selectedRun.results.samples.length - 1;
    const timer = window.setInterval(() => {
      let nextIndex = playbackIndexRef.current + 1;
      if (nextIndex >= lastIndex) {
        nextIndex = lastIndex;
        window.clearInterval(timer);
        setPlaying(false);
      }
      playbackIndexRef.current = nextIndex;
      setSampleIndex(nextIndex);
    }, 60);
    return () => window.clearInterval(timer);
  }, [playing, selectedRun]);

  const handleSelectBody = useCallback((index: number) => setSelectedBodyIndex(index), []);

  function updateBody(index: number, patch: Partial<UniverseBody>) {
    setBodies((current) => current.map((body, position) =>
      position === index ? { ...body, ...patch } : body,
    ));
  }

  function addBody() {
    const usedNames = new Set(bodies.map((body) => body.name.toLowerCase()));
    let suffix = bodies.length + 1;
    while (usedNames.has(`body ${suffix}`.toLowerCase())) suffix += 1;
    const distance = 1 + bodies.length;
    setBodies((current) => [...current, {
      name: `Body ${suffix}`,
      massSolar: 0.000003,
      positionXAu: distance,
      positionYAu: 0,
      positionZAu: 0,
      velocityXAuPerYear: 0,
      velocityYAuPerYear: 0,
      velocityZAuPerYear: 2 * Math.PI / Math.sqrt(distance),
    }]);
  }

  function removeBody(index: number) {
    setBodies((current) => current.filter((_, position) => position !== index));
    setSelectedBodyIndex(0);
  }

  async function handleRun(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (Math.ceil(durationYears / timeStepYears) > 2_000) {
      setError("This run exceeds 2,000 intervals. Shorten the duration or increase the timestep.");
      return;
    }

    setRunning(true);
    setPlaying(false);
    setError("");
    try {
      const run = await runUniverseSimulation(projectId, experimentId, { bodies, durationYears, timeStepYears });
      setSelectedRun(run);
      setSampleIndex(0);
      setSelectedBodyIndex(0);
      try {
        setRuns(await listUniverseRuns(projectId, experimentId));
      } catch (reason: unknown) {
        const detail = reason instanceof Error ? ` ${reason.message}` : "";
        setError(`The run was saved, but its history could not be refreshed.${detail}`);
      }
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "The universe simulation could not be completed.");
    } finally {
      setRunning(false);
    }
  }

  async function openRun(runId: string) {
    setError("");
    setPlaying(false);
    try {
      const run = await getUniverseRun(projectId, experimentId, runId);
      setSelectedRun(run);
      setBodies(run.parameters.bodies);
      setDurationYears(run.parameters.durationYears);
      setTimeStepYears(run.parameters.timeStepYears);
      setSelectedBodyIndex(0);
      setSampleIndex(0);
    } catch (reason) {
      setError(reason instanceof Error ? reason.message : "Couldn't load this saved universe run.");
    }
  }

  const displayedBodies = selectedRun?.parameters.bodies ?? bodies;
  const currentSample = selectedRun?.results.samples[sampleIndex] ?? null;
  const selectedPosition = currentSample?.positions[selectedBodyIndex];
  const selectedDistance = selectedPosition
    ? Math.hypot(selectedPosition.xAu, selectedPosition.yAu, selectedPosition.zAu)
    : null;

  return (
    <section className="mt-8 rounded-3xl border border-[#dce5d8] bg-white p-6 shadow-card sm:p-8">
      <header className="flex flex-wrap items-start justify-between gap-5">
        <div>
          <p className="text-xs font-semibold uppercase tracking-[0.18em] text-moss">Phase 4 · Three.js environment</p>
          <h2 className="mt-3 text-2xl font-semibold tracking-tight text-ink">Universe simulator</h2>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-slate-600">
            Add and place objects in a Physics experiment, then inspect a deterministic N-body trajectory. This run is
            connected to experiment revision {experimentRevision}.
          </p>
        </div>
        <span className="rounded-full bg-lime/40 px-3 py-1 text-xs font-medium text-moss">Model v1.0.0</span>
      </header>

      <div className="mt-6 rounded-2xl bg-paper px-5 py-4">
        <p className="font-mono text-sm text-ink">F = G m₁m₂/r² · velocity-Verlet integration</p>
        <p className="mt-2 text-xs leading-5 text-slate-600">
          Coordinates use astronomical units (AU), time uses years, and mass uses solar masses. The gravitational
          constant is 4π² in these units; a fixed 0.01 AU softening prevents singular close encounters. Rendered object
          sizes are visual aids, not physical scale.
        </p>
      </div>

      <div className="mt-6 grid gap-5 xl:grid-cols-[minmax(0,1.5fr)_minmax(18rem,1fr)]">
        <div>
          <UniverseScene
            bodies={displayedBodies}
            onSelectBody={handleSelectBody}
            run={selectedRun}
            sampleIndex={sampleIndex}
            selectedBodyIndex={selectedBodyIndex}
          />
          <div className="mt-3 flex flex-wrap gap-3 text-xs text-slate-500">
            <span>Drag to orbit · scroll to zoom · click a body to select</span>
            <span>{displayedBodies.length} objects</span>
          </div>
        </div>

        <div className="rounded-2xl border border-[#e5ebe3] p-5">
          <h3 className="font-semibold text-ink">Timeline and object data</h3>
          {selectedRun ? (
            <>
              <div className="mt-4 flex flex-wrap items-center gap-3">
                <button
                  className="rounded-xl border border-slate-200 px-3 py-2 text-sm font-medium text-moss hover:bg-paper"
                  onClick={() => {
                    if (sampleIndex >= selectedRun.results.samples.length - 1) setSampleIndex(0);
                    setPlaying((current) => !current);
                  }}
                  type="button"
                >
                  {playing ? "Pause" : "Play"}
                </button>
                <label className="sr-only" htmlFor="universe-timeline">Simulation time</label>
                <input
                  className="min-w-36 flex-1 accent-[#315b49]"
                  id="universe-timeline"
                  max={selectedRun.results.samples.length - 1}
                  min="0"
                  onChange={(event) => {
                    setPlaying(false);
                    setSampleIndex(Number(event.target.value));
                  }}
                  type="range"
                  value={sampleIndex}
                />
              </div>
              <p className="mt-2 text-xs text-slate-500">
                t = {number(currentSample?.timeYears ?? 0, 4)} years · sample {sampleIndex + 1} of{" "}
                {selectedRun.results.samples.length}
              </p>
              <label className="field-label mt-4">
                Selected object
                <select
                  className="field-input"
                  onChange={(event) => setSelectedBodyIndex(Number(event.target.value))}
                  value={selectedBodyIndex}
                >
                  {displayedBodies.map((body, index) => (
                    <option key={`${body.name}-${index}`} value={index}>{body.name}</option>
                  ))}
                </select>
              </label>
              {selectedPosition && selectedDistance !== null && (
                <dl className="mt-4 grid grid-cols-2 gap-3 text-xs">
                  <DataValue label="X" value={`${number(selectedPosition.xAu)} AU`} />
                  <DataValue label="Y" value={`${number(selectedPosition.yAu)} AU`} />
                  <DataValue label="Z" value={`${number(selectedPosition.zAu)} AU`} />
                  <DataValue label="Distance from origin" value={`${number(selectedDistance)} AU`} />
                </dl>
              )}
            </>
          ) : (
            <p className="mt-3 text-sm leading-6 text-slate-500">
              Run the model or open a saved run to scrub its timeline and inspect numeric object positions.
            </p>
          )}
        </div>
      </div>

      {selectedRun && <UniverseCharts run={selectedRun} bodyIndex={selectedBodyIndex} />}

      {readOnly ? (
        <p className="mt-6 rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800">
          This project is archived. Saved runs remain available, but new universe simulations are disabled.
        </p>
      ) : (
        <form className="mt-8 border-t border-[#e7ece5] pt-7" onSubmit={handleRun}>
          <div className="flex flex-wrap items-center justify-between gap-4">
            <div>
              <h3 className="font-semibold text-ink">Initial conditions</h3>
              <p className="mt-1 text-xs text-slate-500">
                Enter positions and velocities in AU and AU/year. Maximum 12 objects and 2,000 intervals.
              </p>
            </div>
            <button
              className="rounded-xl border border-slate-200 px-4 py-2 text-sm font-medium text-moss hover:bg-paper disabled:opacity-50"
              disabled={bodies.length >= 12 || running}
              onClick={addBody}
              type="button"
            >
              Add object
            </button>
          </div>

          <div className="mt-4 space-y-3">
            {bodies.map((body, index) => (
              <details className="rounded-2xl border border-[#e5ebe3] px-4 py-3" key={index}>
                <summary className="cursor-pointer text-sm font-medium text-ink">
                  <span className="ml-1">{body.name || `Object ${index + 1}`}</span>
                  <span className="ml-2 text-xs font-normal text-slate-500">{number(body.massSolar, 6)} M☉</span>
                </summary>
                <div className="mt-4 grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
                  <label className="field-label">
                    Name
                    <input
                      className="field-input"
                      maxLength={32}
                      onChange={(event) => updateBody(index, { name: event.target.value })}
                      required
                      value={body.name}
                    />
                  </label>
                  <BodyNumberField
                    label="Mass (solar masses)"
                    max="100"
                    min="0.000001"
                    onChange={(massSolar) => updateBody(index, { massSolar })}
                    step="0.000001"
                    value={body.massSolar}
                  />
                  <BodyNumberField label="X (AU)" max="100" min="-100" onChange={(positionXAu) => updateBody(index, { positionXAu })} step="0.1" value={body.positionXAu} />
                  <BodyNumberField label="Y (AU)" max="100" min="-100" onChange={(positionYAu) => updateBody(index, { positionYAu })} step="0.1" value={body.positionYAu} />
                  <BodyNumberField label="Z (AU)" max="100" min="-100" onChange={(positionZAu) => updateBody(index, { positionZAu })} step="0.1" value={body.positionZAu} />
                  <BodyNumberField label="Vx (AU/year)" max="50" min="-50" onChange={(velocityXAuPerYear) => updateBody(index, { velocityXAuPerYear })} step="0.001" value={body.velocityXAuPerYear} />
                  <BodyNumberField label="Vy (AU/year)" max="50" min="-50" onChange={(velocityYAuPerYear) => updateBody(index, { velocityYAuPerYear })} step="0.001" value={body.velocityYAuPerYear} />
                  <BodyNumberField label="Vz (AU/year)" max="50" min="-50" onChange={(velocityZAuPerYear) => updateBody(index, { velocityZAuPerYear })} step="0.001" value={body.velocityZAuPerYear} />
                </div>
                <button
                  className="mt-3 text-xs font-medium text-red-700 hover:text-red-900 disabled:text-slate-400"
                  disabled={bodies.length <= 2 || running}
                  onClick={() => removeBody(index)}
                  type="button"
                >
                  Remove object
                </button>
              </details>
            ))}
          </div>

          <div className="mt-5 grid gap-4 sm:grid-cols-2">
            <label className="field-label">
              Duration (years)
              <input
                className="field-input"
                max="100"
                min="0.1"
                onChange={(event) => setDurationYears(Number(event.target.value))}
                required
                step="0.1"
                type="number"
                value={durationYears}
              />
            </label>
            <label className="field-label">
              Timestep (years)
              <input
                className="field-input"
                max="0.1"
                min="0.001"
                onChange={(event) => setTimeStepYears(Number(event.target.value))}
                required
                step="0.001"
                type="number"
                value={timeStepYears}
              />
            </label>
          </div>
          <div className="mt-5 flex flex-wrap items-center gap-4">
            <button className="button-primary" disabled={running} type="submit">
              {running ? "Calculating…" : "Run universe simulation"}
            </button>
            <p className="text-xs text-slate-500">Saved against Physics experiment revision {experimentRevision}.</p>
          </div>
        </form>
      )}

      {error && (
        <p aria-live="polite" className="mt-5 rounded-xl border border-red-200 bg-white px-4 py-3 text-sm text-red-700">
          {error}
        </p>
      )}

      <section className="mt-8 border-t border-[#e7ece5] pt-6">
        <div className="flex items-center justify-between gap-4">
          <h3 className="font-semibold text-ink">Connected universe runs</h3>
          <span className="text-xs text-slate-500">
            {loading ? "Loading…" : `${runs.length} run${runs.length === 1 ? "" : "s"}`}
          </span>
        </div>
        {runs.length === 0 && !loading ? (
          <p className="mt-3 rounded-xl bg-paper px-4 py-3 text-sm text-slate-500">
            No universe runs are saved for this experiment yet.
          </p>
        ) : (
          <ul className="mt-3 grid gap-2 sm:grid-cols-2 xl:grid-cols-3">
            {runs.map((run) => (
              <li key={run.id}>
                <button
                  aria-current={selectedRun?.id === run.id ? "true" : undefined}
                  className="w-full rounded-xl border border-[#e4eae2] px-4 py-3 text-left transition hover:border-moss/40 hover:bg-paper"
                  onClick={() => void openRun(run.id)}
                  type="button"
                >
                  <span className="block text-sm font-medium text-ink">
                    Revision {run.experimentRevision} · {formatDate(run.createdAt)}
                  </span>
                  <span className="mt-1 block text-xs text-slate-500">
                    {run.objectCount} objects · {number(run.durationYears, 2)} years · {run.modelVersion}
                  </span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>

      <p className="mt-5 text-xs leading-5 text-slate-500">
        Educational Newtonian point-mass model with fixed-step velocity-Verlet integration. The fixed softening avoids
        singular forces but is not a collision or physical-radius model. It excludes relativistic effects, external
        bodies, and physical object size; trajectories are not astronomical predictions.
      </p>
    </section>
  );
}

function BodyNumberField({
  label,
  min,
  max,
  step,
  value,
  onChange,
}: {
  label: string;
  min: string;
  max: string;
  step: string;
  value: number;
  onChange: (value: number) => void;
}) {
  return (
    <label className="field-label">
      {label}
      <input
        className="field-input"
        max={max}
        min={min}
        onChange={(event) => onChange(Number(event.target.value))}
        required
        step={step}
        type="number"
        value={value}
      />
    </label>
  );
}

function DataValue({ label, value }: { label: string; value: string }) {
  return (
    <div className="rounded-xl bg-paper p-3">
      <dt className="text-slate-500">{label}</dt>
      <dd className="mt-1 font-medium text-ink">{value}</dd>
    </div>
  );
}

function UniverseCharts({ run, bodyIndex }: { run: UniverseRun; bodyIndex: number }) {
  const samples = run.results.samples;
  const energyPoints = samples.map((sample) => sample.totalEnergy);
  const positions = samples.map((sample) => sample.positions[bodyIndex]);
  const distances = positions.map((position) => Math.hypot(position.xAu, position.yAu, position.zAu));
  return (
    <div className="mt-6 grid gap-4 lg:grid-cols-2">
      <TimeSeriesChart
        label="Selected object distance from origin"
        samples={samples}
        unit="AU"
        values={distances}
      />
      <TimeSeriesChart
        label="Total system energy"
        samples={samples}
        unit="M☉·AU²/year²"
        values={energyPoints}
      />
    </div>
  );
}

function TimeSeriesChart({
  label,
  samples,
  unit,
  values,
}: {
  label: string;
  samples: UniverseSample[];
  unit: string;
  values: number[];
}) {
  const { min, max } = bounds(values);
  const start = samples[0].timeYears;
  const end = samples[samples.length - 1].timeYears;
  const points = samples.map((sample, index) => (
    `${chartX(sample.timeYears, start, end).toFixed(2)},${chartY(values[index], min, max).toFixed(2)}`
  )).join(" ");
  return (
    <div className="rounded-2xl border border-[#e5ebe3] p-4">
      <h3 className="text-sm font-medium text-ink">{label}</h3>
      <svg aria-label={`${label} over simulation time`} className="mt-3 w-full" role="img" viewBox="0 0 640 220">
        <line stroke="#dce5d8" x1="44" x2="624" y1="16" y2="16" />
        <line stroke="#dce5d8" x1="44" x2="624" y1="188" y2="188" />
        <line stroke="#dce5d8" x1="44" x2="44" y1="16" y2="188" />
        <polyline fill="none" points={points} stroke="#315b49" strokeLinejoin="round" strokeWidth="2" />
      </svg>
      <div className="flex justify-between pl-11 text-[10px] text-slate-500">
        <span>{number(min)} {unit}</span>
        <span>{number(start, 2)}–{number(end, 2)} years</span>
        <span>{number(max)} {unit}</span>
      </div>
    </div>
  );
}

function UniverseScene({
  bodies,
  run,
  sampleIndex,
  selectedBodyIndex,
  onSelectBody,
}: {
  bodies: UniverseBody[];
  run: UniverseRun | null;
  sampleIndex: number;
  selectedBodyIndex: number;
  onSelectBody: (index: number) => void;
}) {
  const hostRef = useRef<HTMLDivElement>(null);
  const meshRef = useRef<THREE.Mesh[]>([]);
  const currentPositionsRef = useRef<UniverseSample["positions"]>([]);
  const selectedRef = useRef(selectedBodyIndex);
  const [renderError, setRenderError] = useState("");

  useEffect(() => {
    selectedRef.current = selectedBodyIndex;
    meshRef.current.forEach((mesh, index) => {
      const material = mesh.material as THREE.MeshStandardMaterial;
      material.emissiveIntensity = index === selectedBodyIndex ? 0.8 : 0.22;
    });
  }, [selectedBodyIndex]);

  useEffect(() => {
    const host = hostRef.current;
    if (!host) return;

    let renderer: THREE.WebGLRenderer;
    try {
      renderer = new THREE.WebGLRenderer({ antialias: true, powerPreference: "low-power" });
    } catch (reason) {
      setRenderError(reason instanceof Error
        ? `3D rendering is unavailable in this browser: ${reason.message}`
        : "3D rendering is unavailable in this browser.");
      return;
    }
    setRenderError("");

    const scene = new THREE.Scene();
    scene.background = new THREE.Color("#050914");
    const camera = new THREE.PerspectiveCamera(48, 1, 0.01, 100_000);
    const controls = new OrbitControls(camera, renderer.domElement);
    controls.enableDamping = true;
    controls.dampingFactor = 0.08;
    controls.minDistance = 0.2;
    const bounds = new THREE.Box3();
    if (run) {
      run.results.samples.forEach((sample) => sample.positions.forEach((position) => {
        bounds.expandByPoint(new THREE.Vector3(position.xAu, position.yAu, position.zAu));
      }));
    } else {
      bodies.forEach((body) => {
        bounds.expandByPoint(new THREE.Vector3(body.positionXAu, body.positionYAu, body.positionZAu));
      });
    }
    const sceneSphere = bounds.getBoundingSphere(new THREE.Sphere());
    const focus = sceneSphere.center;
    const viewDistance = Math.max(9, sceneSphere.radius * 2.6);
    camera.position.set(
      focus.x + viewDistance * 0.45,
      focus.y + viewDistance * 0.75,
      focus.z + viewDistance,
    );
    controls.target.copy(focus);
    controls.maxDistance = Math.max(2_000, viewDistance * 30);
    scene.add(new THREE.HemisphereLight(0xc9d8ff, 0x171323, 1.8));
    const keyLight = new THREE.PointLight(0xffffff, 45, 0, 2);
    keyLight.position.copy(focus);
    scene.add(keyLight);

    const grid = new THREE.GridHelper(40, 40, 0x34506b, 0x1d2c40);
    grid.position.set(focus.x, focus.y - 0.02, focus.z);
    scene.add(grid);
    const axes = new THREE.AxesHelper(2);
    axes.position.copy(focus);
    scene.add(axes);

    const starPositions = makeStarField();
    const starGeometry = new THREE.BufferGeometry();
    starGeometry.setAttribute("position", new THREE.Float32BufferAttribute(starPositions, 3));
    const starField = new THREE.Points(
      starGeometry,
      new THREE.PointsMaterial({ color: 0x91a7c7, size: 0.045, transparent: true, opacity: 0.65 }),
    );
    scene.add(starField);

    const sphereGeometry = new THREE.SphereGeometry(1, 24, 16);
    const meshes = bodies.map((body, index) => {
      const material = new THREE.MeshStandardMaterial({
        color: colors[index % colors.length],
        emissive: colors[index % colors.length],
        emissiveIntensity: index === selectedRef.current ? 0.8 : 0.22,
        roughness: 0.38,
        metalness: 0.05,
      });
      const mesh = new THREE.Mesh(sphereGeometry, material);
      mesh.userData.bodyIndex = index;
      mesh.scale.setScalar(Math.min(0.4, 0.075 + 0.08 * Math.log10(1 + body.massSolar)));
      mesh.position.set(body.positionXAu, body.positionYAu, body.positionZAu);
      scene.add(mesh);
      return mesh;
    });
    meshRef.current = meshes;

    const trailLines = bodies.map((_, index) => {
      const points = run
        ? run.results.samples.map((sample) => {
          const position = sample.positions[index];
          return new THREE.Vector3(position.xAu, position.yAu, position.zAu);
        })
        : [];
      const geometry = new THREE.BufferGeometry().setFromPoints(points);
      const material = new THREE.LineBasicMaterial({
        color: colors[index % colors.length],
        transparent: true,
        opacity: index === selectedRef.current ? 0.78 : 0.22,
      });
      const line = new THREE.Line(geometry, material);
      scene.add(line);
      return line;
    });

    const resize = () => {
      const width = Math.max(host.clientWidth, 1);
      const height = Math.max(host.clientHeight, 1);
      renderer.setPixelRatio(Math.min(window.devicePixelRatio || 1, 2));
      renderer.setSize(width, height, false);
      camera.aspect = width / height;
      camera.updateProjectionMatrix();
    };
    const raycaster = new THREE.Raycaster();
    const pointer = new THREE.Vector2();
    const handlePointerDown = (event: PointerEvent) => {
      const bounds = renderer.domElement.getBoundingClientRect();
      pointer.x = ((event.clientX - bounds.left) / bounds.width) * 2 - 1;
      pointer.y = -((event.clientY - bounds.top) / bounds.height) * 2 + 1;
      raycaster.setFromCamera(pointer, camera);
      const hit = raycaster.intersectObjects(meshes)[0];
      if (hit) onSelectBody(Number(hit.object.userData.bodyIndex));
    };
    renderer.domElement.addEventListener("pointerdown", handlePointerDown);
    host.appendChild(renderer.domElement);
    resize();
    window.addEventListener("resize", resize);

    let frame = 0;
    const render = () => {
      frame = window.requestAnimationFrame(render);
      currentPositionsRef.current.forEach((position, index) => {
        if (meshes[index]) meshes[index].position.set(position.xAu, position.yAu, position.zAu);
      });
      controls.update();
      renderer.render(scene, camera);
    };
    render();

    return () => {
      window.cancelAnimationFrame(frame);
      window.removeEventListener("resize", resize);
      renderer.domElement.removeEventListener("pointerdown", handlePointerDown);
      controls.dispose();
      meshes.forEach((mesh) => (mesh.material as THREE.Material).dispose());
      trailLines.forEach((line) => (line.material as THREE.Material).dispose());
      sphereGeometry.dispose();
      starGeometry.dispose();
      (starField.material as THREE.Material).dispose();
      scene.traverse((object) => {
        if (object instanceof THREE.GridHelper || object instanceof THREE.AxesHelper) {
          object.geometry.dispose();
          const material = object.material;
          if (Array.isArray(material)) material.forEach((item) => item.dispose());
          else material.dispose();
        }
      });
      renderer.dispose();
      if (host.contains(renderer.domElement)) host.removeChild(renderer.domElement);
      meshRef.current = [];
    };
  }, [bodies, onSelectBody, run]);

  useEffect(() => {
    const positions = run?.results.samples[Math.min(sampleIndex, run.results.samples.length - 1)]?.positions;
    currentPositionsRef.current = positions ?? bodies.map((body) => ({
      xAu: body.positionXAu,
      yAu: body.positionYAu,
      zAu: body.positionZAu,
    }));
  }, [bodies, run, sampleIndex]);

  return (
    <div className="relative overflow-hidden rounded-2xl border border-[#1c2a3e] bg-[#050914]">
      <div className="h-[400px] w-full sm:h-[480px]" ref={hostRef} />
      {renderError && (
        <p aria-live="polite" className="absolute inset-x-4 bottom-4 rounded-xl bg-white/95 px-4 py-3 text-sm text-red-700">
          {renderError}
        </p>
      )}
      <div className="pointer-events-none absolute left-4 top-4 rounded-lg bg-[#080f1dd9] px-3 py-2 text-xs text-slate-200">
        Three-dimensional scene · AU
      </div>
    </div>
  );
}

function makeStarField(): number[] {
  let seed = 41;
  const random = () => {
    seed = (seed * 1664525 + 1013904223) % 4_294_967_296;
    return seed / 4_294_967_296;
  };
  const positions: number[] = [];
  for (let index = 0; index < 600; index++) {
    const radius = 30 + random() * 170;
    const theta = random() * 2 * Math.PI;
    const phi = Math.acos(2 * random() - 1);
    positions.push(
      radius * Math.sin(phi) * Math.cos(theta),
      radius * Math.cos(phi),
      radius * Math.sin(phi) * Math.sin(theta),
    );
  }
  return positions;
}

function bounds(values: number[]) {
  let min = Math.min(...values);
  let max = Math.max(...values);
  if (min === max) {
    const padding = Math.max(Math.abs(min) * 0.1, 0.01);
    min -= padding;
    max += padding;
  } else {
    const padding = (max - min) * 0.05;
    min -= padding;
    max += padding;
  }
  return { min, max };
}

function chartX(time: number, start: number, end: number): number {
  return 44 + (time - start) / (end - start || 1) * 580;
}

function chartY(value: number, min: number, max: number): number {
  return 188 - (value - min) / (max - min) * 172;
}

function formatDate(value: string): string {
  return new Intl.DateTimeFormat(undefined, { dateStyle: "medium", timeStyle: "short" }).format(new Date(value));
}
