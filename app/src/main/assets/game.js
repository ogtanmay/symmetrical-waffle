import * as THREE from "./vendor/three.module.min.js";

(() => {
  const error = document.getElementById("error");
  let renderer;
  try {
    renderer = new THREE.WebGLRenderer({ antialias: false, alpha: false, powerPreference: "low-power", stencil: false });
  } catch (e) {
    error.style.display = "flex";
    return;
  }
  document.body.appendChild(renderer.domElement);

  const params = new URLSearchParams(location.search);
  const scene = new THREE.Scene();
  scene.background = new THREE.Color(0x86b9c9);
  const camera = new THREE.PerspectiveCamera(57, innerWidth / innerHeight, 0.5, 550);
  const clock = new THREE.Clock();
  const root = new THREE.Group();
  scene.add(root);
  const shared = {};
  const planes = {};
  const planeMats = {};
  const inputs = Object.create(null);
  const vehicles = [];
  const cops = [];
  const pedestrians = [];
  const projectiles = [];
  const particles = [];
  const explosiveProps = [];
  const cityLimit = 158;
  let quality = params.get("quality") === "low" ? "low" : params.get("quality") === "high" ? "high" : "medium";
  let mode = params.get("mode") || "freeroam";
  let chapter = THREE.MathUtils.clamp(Number(params.get("chapter")) || 1, 1, 5);
  let score = 0;
  let wanted = 0;
  let health = 100;
  let armor = 75;
  let fired = false;
  let shotCooldown = 0;
  let missionClock = 90;
  let checkpointIndex = 0;
  let cameraYaw = 0;
  let cameraPitch = 0.27;
  let lastPointerX = 0;
  let lastStats = 0;
  let lastFrameAt = 0;
  let frameHandle = 0;
  let disposed = false;
  const player = { x: 0, z: 0, yaw: 0, speed: 0, damage: 0, inCar: true, nitro: 100 };
  let playerAvatar = null;

  function material(color, roughness = 0.85, metalness = 0) {
    return new THREE.MeshStandardMaterial({ color, roughness, metalness, flatShading: true });
  }
  function geometry(w, h, d) {
    const key = `${w}_${h}_${d}`;
    if (!shared[key]) shared[key] = new THREE.BoxGeometry(w, h, d);
    return shared[key];
  }
  function box(parent, x, y, z, w, h, d, mat) {
    const mesh = new THREE.Mesh(geometry(w, h, d), mat);
    mesh.position.set(x, y, z);
    mesh.castShadow = quality !== "low";
    mesh.receiveShadow = true;
    parent.add(mesh);
    return mesh;
  }
  function floor(x, z, w, d, color) {
    const key = `${w}_${d}`;
    if (!planes[key]) planes[key] = new THREE.PlaneGeometry(w, d);
    if (!planeMats[color]) planeMats[color] = material(color);
    const mesh = new THREE.Mesh(planes[key], planeMats[color]);
    mesh.rotation.x = -Math.PI / 2;
    mesh.position.set(x, 0, z);
    mesh.receiveShadow = true;
    root.add(mesh);
    return mesh;
  }
  const mats = {
    road: material(0x303a40), lane: material(0xd0c8ab), sidewalk: material(0x92999a),
    glass: new THREE.MeshStandardMaterial({ color: 0x7db5c2, roughness: 0.32, metalness: 0.28 }),
    white: material(0xe4e4dc), dark: material(0x182126), tire: material(0x15191b),
    red: material(0xdf5144), blue: material(0x3288b7), green: material(0x589977),
    yellow: material(0xe8a948), palm: material(0x397d5c), trunk: material(0x805b3d),
    containerBlue: material(0x426e83), containerOrange: material(0xb76742),
    containerGreen: material(0x467563), lamp: material(0xe7d790, 0.3)
  };
  const buildingMats = [0x52616b, 0x6a7778, 0x72787a, 0x555d68, 0x85827b].map(c => material(c));
  const checkpoints = [{ x: 112, z: 42 }, { x: 88, z: 122 }, { x: -40, z: 100 }, { x: -85, z: -30 }];
  const storyRoutes = [
    checkpoints,
    [{ x: 112, z: 42 }, { x: 88, z: -118 }, { x: 148, z: -122 }, { x: -40, z: -58 }],
    [{ x: -40, z: 100 }, { x: -88, z: 70 }, { x: -118, z: 120 }, { x: 0, z: 120 }],
    [{ x: 88, z: 122 }, { x: 112, z: 42 }, { x: 148, z: 82 }, { x: 30, z: 88 }],
    [{ x: -85, z: -30 }, { x: 88, z: 122 }, { x: -40, z: 100 }, { x: 112, z: 42 }]
  ];
  const playerCar = createCar(0x16a8a4, true);
  playerCar.position.y = 0;
  root.add(playerCar);
  const playerBody = playerCar;

  function seeded(seed) {
    let s = seed >>> 0;
    return () => {
      s = (s * 1664525 + 1013904223) >>> 0;
      return s / 4294967296;
    };
  }

  function buildCity() {
    floor(0, 0, 420, 420, 0x66756f);
    floor(0, -184, 420, 72, 0x286a83);
    floor(180, 0, 62, 420, 0x286a83);
    for (let k = -2; k <= 2; k++) {
      const p = k * 60;
      floor(p, 0, 16, 360, 0x303a40);
      floor(0, p, 360, 16, 0x303a40);
      floor(p, 0, 0.24, 350, 0xd7d0ac);
      floor(0, p, 350, 0.24, 0xd7d0ac);
      for (let c = -5; c <= 5; c++) {
        floor(p + (c - 0.5) * 2.7, 0, 1.1, 0.18, 0xb9b6a4);
        floor(0, p + (c - 0.5) * 2.7, 0.18, 1.1, 0xb9b6a4);
      }
    }

    const rand = seeded(84721);
    const blocks = new THREE.Group();
    root.add(blocks);
    for (let bx = -2; bx < 2; bx++) {
      for (let bz = -2; bz < 2; bz++) {
        const cx = bx * 60 + 30;
        const cz = bz * 60 + 30;
        const district = districtAt(cx, cz);
        floor(cx, cz, 42, 42, district === "coast" ? 0xb3a38a : district === "harbor" ? 0x7c8580 : 0x8c938f);
        for (let i = 0; i < 9; i++) {
          const x = cx + (rand() - 0.5) * 38;
          const z = cz + (rand() - 0.5) * 38;
          if (district === "coast" && rand() > 0.38) {
            createPalm(x, z);
          } else if (district === "harbor") {
            const m = [mats.containerBlue, mats.containerOrange, mats.containerGreen][i % 3];
            const c = box(blocks, x, 1.7 + (i % 2) * 3.2, z, 10, 3.4, 4.2, m);
            c.rotation.y = Math.round(rand() * 3) * Math.PI / 2;
          } else if (district === "yard" && i % 4 === 0) {
            box(blocks, x, 0.6, z, 10, 1.2, 8, mats.yellow);
            box(blocks, x + 5.2, 3, z, 0.6, 6, 0.6, mats.dark);
          } else {
            const h = district === "downtown" ? 14 + rand() * 36 : 5 + rand() * 12;
            const w = 7 + rand() * 7;
            const d = 7 + rand() * 8;
            const building = box(blocks, x, h / 2, z, w, h, d, buildingMats[Math.floor(rand() * buildingMats.length)]);
            if (district === "downtown" && h > 30) {
              box(blocks, x, h + 1.5, z, 1.3, 3, 1.3, mats.dark);
            }
            if (district === "harbor" && i === 1) {
              box(blocks, x, 8, z, 0.7, 16, 0.7, mats.yellow);
              box(blocks, x + 8, 15, z, 18, 0.6, 0.6, mats.yellow);
            }
            building.userData.district = district;
          }
        }
      }
    }
    for (let i = 0; i < 24; i++) {
      const p = (i - 12) * 14;
      createLamp(p, -10);
      createLamp(-10, p);
    }
    for (let i = 0; i < 8; i++) {
      const ramp = box(root, 100 + i * 4, 0.7, 90, 12, 1.4, 8, mats.yellow);
      ramp.rotation.z = -0.13;
    }
    const barrelGeometry = new THREE.CylinderGeometry(0.65, 0.65, 1.4, 8);
    for (let i = 0; i < 12; i++) {
      const barrel = new THREE.Mesh(barrelGeometry, i % 2 ? mats.red : mats.yellow);
      barrel.position.set(82 + (i % 4) * 5, 0.7, 62 + Math.floor(i / 4) * 6);
      barrel.castShadow = quality !== "low";
      root.add(barrel);
      explosiveProps.push({ mesh: barrel, active: true });
    }
    for (let i = 0; i < (quality === "low" ? 2 : 6); i++) {
      createCar([0x8c3d45, 0x377c99, 0x90744a, 0x687d63, 0xd7d8d1, 0x302a34][i], false, i);
    }
    for (let i = 0; i < (quality === "low" ? 2 : 5); i++) createPedestrian(-20 + i * 11, 12 + (i % 2) * 6);
  }

  function districtAt(x, z) {
    if (z < -90) return "coast";
    if (x < 0 && z > 0) return "harbor";
    if (x > 0 && z > 0) return "yard";
    return "downtown";
  }
  function createPalm(x, z) {
    const trunk = new THREE.Mesh(new THREE.CylinderGeometry(0.35, 0.6, 6, 5), mats.trunk);
    trunk.position.set(x, 3, z);
    root.add(trunk);
    for (let i = 0; i < 5; i++) {
      const leaf = new THREE.Mesh(new THREE.ConeGeometry(1.3, 7, 4), mats.palm);
      leaf.position.set(x + Math.cos(i * 1.26) * 2.2, 6.4, z + Math.sin(i * 1.26) * 2.2);
      leaf.rotation.z = Math.cos(i * 1.26) * 0.82;
      leaf.rotation.x = Math.sin(i * 1.26) * 0.82;
      root.add(leaf);
    }
  }
  function createLamp(x, z) {
    const pole = new THREE.Mesh(new THREE.CylinderGeometry(0.08, 0.14, 5, 5), mats.dark);
    pole.position.set(x, 2.5, z);
    root.add(pole);
    box(root, x + 0.75, 4.8, z, 1.7, 0.13, 0.13, mats.dark);
    box(root, x + 1.45, 4.62, z, 0.5, 0.2, 0.4, mats.lamp);
  }

  function createCar(color, isPlayer, index = 0) {
    const car = new THREE.Group();
    const paint = material(color, 0.42, 0.16);
    box(car, 0, 0.75, 0, 2.3, 0.68, 4.1, paint);
    box(car, 0, 1.35, -0.15, 1.85, 0.72, 2.15, paint);
    const windshield = box(car, 0, 1.38, 0.98, 1.67, 0.5, 0.08, mats.glass);
    windshield.rotation.x = -0.22;
    box(car, 0, 1.35, -1.28, 1.72, 0.48, 0.08, mats.glass);
    box(car, 0, 0.48, 2.1, 1.8, 0.16, 0.13, mats.lamp);
    box(car, 0, 0.48, -2.1, 1.8, 0.16, 0.13, mats.red);
    const wheels = [];
    for (const x of [-1.12, 1.12]) {
      for (const z of [-1.35, 1.35]) {
        const wheel = new THREE.Mesh(new THREE.CylinderGeometry(0.48, 0.48, 0.36, 10), mats.tire);
        wheel.rotation.z = Math.PI / 2;
        wheel.position.set(x, 0.47, z);
        car.add(wheel);
        wheels.push(wheel);
      }
    }
    if (!isPlayer && index % 3 === 0) {
      box(car, 0, 1.95, -0.1, 1.45, 0.18, 0.48, mats.blue);
    }
    car.userData.wheels = wheels;
    car.userData.steer = isPlayer;
    if (isPlayer) return car;
    car.position.set(-80 + index * 32, 0, -10 + (index % 2) * 22);
    car.rotation.y = index % 2 ? Math.PI / 2 : 0;
    root.add(car);
    vehicles.push({ mesh: car, x: car.position.x, z: car.position.z, yaw: car.rotation.y, speed: 4 + index });
    return car;
  }
  function createPedestrian(x, z) {
    const person = createCharacter();
    person.position.set(x, 0, z);
    root.add(person);
    pedestrians.push(person);
  }
  function createCharacter() {
    const person = new THREE.Group();
    const shirt = material([0xd87e59, 0x627eb1, 0xcbb954, 0x63a17b][pedestrians.length % 4]);
    const head = new THREE.Mesh(new THREE.SphereGeometry(0.28, 7, 6), material(0xb77b5c));
    head.position.y = 1.65;
    person.add(head);
    box(person, 0, 1.05, 0, 0.55, 0.82, 0.32, shirt);
    box(person, -0.18, 0.37, 0, 0.16, 0.52, 0.2, mats.dark);
    box(person, 0.18, 0.37, 0, 0.16, 0.52, 0.2, mats.dark);
    return person;
  }

  function makePools() {
    for (let i = 0; i < 24; i++) {
      if (!shared.projectile) shared.projectile = new THREE.SphereGeometry(0.18, 6, 5);
      if (!shared.particle) shared.particle = new THREE.SphereGeometry(0.16, 5, 4);
      const mesh = new THREE.Mesh(shared.projectile, mats.yellow);
      mesh.visible = false;
      root.add(mesh);
      projectiles.push({ mesh, velocity: new THREE.Vector3(), life: 0 });
    }
    for (let i = 0; i < 38; i++) {
      const mesh = new THREE.Mesh(shared.particle, i % 3 ? mats.yellow : mats.red);
      mesh.visible = false;
      root.add(mesh);
      particles.push({ mesh, velocity: new THREE.Vector3(), life: 0 });
    }
  }
  function fire() {
    const p = projectiles.find(item => item.life <= 0);
    if (!p) return;
    const dir = new THREE.Vector3(Math.sin(player.yaw), 0.05, Math.cos(player.yaw));
    p.mesh.position.set(player.x + dir.x * 2.5, 1.1, player.z + dir.z * 2.5);
    p.velocity.copy(dir).multiplyScalar(37);
    p.life = 1.1;
    score += 12;
    wanted = Math.min(5, Math.max(1, wanted + (Math.random() < 0.15 ? 1 : 0)));
  }
  function burst(x, y, z) {
    for (let i = 0; i < 10; i++) {
      const p = particles.find(item => item.life <= 0);
      if (!p) break;
      p.mesh.visible = true;
      p.mesh.position.set(x, y, z);
      p.velocity.set((Math.random() - 0.5) * 12, Math.random() * 9, (Math.random() - 0.5) * 12);
      p.life = 0.6 + Math.random() * 0.5;
    }
  }

  function buildCops() {
    if (cops.length >= Math.min(wanted, quality === "low" ? 1 : 5)) return;
    const car = createCar(0xe6e9e9, false, 5 + cops.length);
    vehicles.pop();
    const redLight = box(car, -0.48, 1.95, -0.1, 0.42, 0.15, 0.35, mats.red);
    const blueLight = box(car, 0.48, 1.95, -0.1, 0.42, 0.15, 0.35, mats.blue);
    cops.push({ mesh: car, redLight, blueLight, x: player.x - 26, z: player.z - 22, yaw: 0, speed: 0 });
  }

  function initialize() {
    buildCity();
    makePools();
    playerAvatar = createCharacter();
    playerAvatar.visible = false;
    root.add(playerAvatar);
    const hemi = new THREE.HemisphereLight(0xc9eaf4, 0x434d45, quality === "low" ? 1.35 : 1.1);
    scene.add(hemi);
    const sun = new THREE.DirectionalLight(0xffdfb2, quality === "low" ? 1.1 : 1.5);
    sun.position.set(-70, 120, -40);
    sun.castShadow = quality !== "low";
    sun.shadow.mapSize.set(512, 512);
    sun.shadow.camera.left = -110;
    sun.shadow.camera.right = 110;
    sun.shadow.camera.top = 110;
    sun.shadow.camera.bottom = -110;
    scene.add(sun);
    applyQuality(quality, true);
    addEventListener("resize", resize);
    addEventListener("keydown", keydown);
    addEventListener("keyup", keyup);
    addEventListener("pointerdown", pointerDown, { passive: true });
    addEventListener("pointermove", pointerMove, { passive: true });
    addEventListener("pointerup", pointerUp, { passive: true });
    document.addEventListener("visibilitychange", visibility);
    renderer.domElement.addEventListener("webglcontextlost", contextLost, false);
    resize();
    frameHandle = requestAnimationFrame(frame);
  }

  function applyQuality(level, force = false) {
    if (level === quality && !force) return;
    quality = level;
    renderer.setPixelRatio(Math.min(devicePixelRatio || 1, level === "low" ? 1 : 1.35));
    renderer.shadowMap.enabled = level !== "low";
    renderer.shadowMap.type = THREE.PCFSoftShadowMap;
    renderer.setSize(innerWidth, innerHeight, false);
    scene.fog = new THREE.FogExp2(0x86b9c9, level === "low" ? 0.008 : 0.0027);
    root.traverse(object => { if (object.isMesh) object.castShadow = level !== "low"; });
    scene.traverse(object => {
      if (object.isDirectionalLight) object.castShadow = level !== "low";
    });
  }
  function resize() {
    camera.aspect = innerWidth / innerHeight;
    camera.updateProjectionMatrix();
    renderer.setPixelRatio(Math.min(devicePixelRatio || 1, quality === "low" ? 1 : 1.35));
    renderer.setSize(innerWidth, innerHeight, false);
  }
  function setMode(value) {
    if (mode === value) return;
    mode = value;
    missionClock = 90;
    checkpointIndex = 0;
    score = 0;
  }
  function setChapter(value) {
    const next = THREE.MathUtils.clamp(Number(value) || 1, 1, 5);
    if (chapter === next) return;
    chapter = next;
    missionClock = 90;
    checkpointIndex = 0;
  }
  function input(name, active) {
    inputs[name] = active;
    if (name === "fire") fired = active;
    if (name === "hijack" && active) toggleVehicle();
  }
  function toggleVehicle() {
    if (player.inCar) {
      player.inCar = false;
    } else {
      let closest = null;
      let closestDistance = 13;
      vehicles.forEach((vehicle, i) => {
        const distance = Math.hypot(vehicle.mesh.position.x - player.x, vehicle.mesh.position.z - player.z);
        if (distance < closestDistance) { closest = { vehicle, i }; closestDistance = distance; }
      });
      if (closest) {
        player.x = closest.vehicle.mesh.position.x;
        player.z = closest.vehicle.mesh.position.z;
        player.yaw = closest.vehicle.mesh.rotation.y;
        root.remove(closest.vehicle.mesh);
        vehicles.splice(closest.i, 1);
        player.inCar = true;
      }
    }
    player.speed *= 0.25;
    playerCar.visible = player.inCar;
    playerAvatar.visible = !player.inCar;
  }
  function keydown(event) {
    const keys = { w: "forward", ArrowUp: "forward", s: "brake", ArrowDown: "brake", a: "left", ArrowLeft: "left", d: "right", ArrowRight: "right", " ": "jump", Shift: "nitro", e: "hijack", f: "fire" };
    if (keys[event.key]) { event.preventDefault(); input(keys[event.key], true); }
  }
  function keyup(event) {
    const keys = { w: "forward", ArrowUp: "forward", s: "brake", ArrowDown: "brake", a: "left", ArrowLeft: "left", d: "right", ArrowRight: "right", " ": "jump", Shift: "nitro", e: "hijack", f: "fire" };
    if (keys[event.key]) input(keys[event.key], false);
  }
  function pointerDown(event) { lastPointerX = event.clientX; }
  function pointerMove(event) {
    if (event.buttons && event.clientX > innerWidth * 0.38) {
      cameraYaw -= (event.clientX - lastPointerX) * 0.008;
      cameraPitch = THREE.MathUtils.clamp(cameraPitch + event.movementY * 0.003, 0.1, 0.65);
    }
    lastPointerX = event.clientX;
  }
  function pointerUp() {}
  function visibility() {
    if (document.hidden) cancelAnimationFrame(frameHandle);
    else { clock.getDelta(); frameHandle = requestAnimationFrame(frame); }
  }
  function contextLost(event) {
    event.preventDefault();
    cancelAnimationFrame(frameHandle);
    error.textContent = "Graphics paused. Reopen the game if the scene does not return.";
    error.style.display = "flex";
  }

  function tick(dt) {
    dt = Math.min(dt, 0.045);
    const accelerating = inputs.forward || inputs.gas;
    const braking = inputs.brake;
    const steering = (inputs.left ? 1 : 0) - (inputs.right ? 1 : 0);
    const nitro = inputs.nitro && player.nitro > 0;
    const maxSpeed = player.inCar ? (nitro ? 40 : 25) : 7;
    player.speed += (accelerating ? (player.inCar ? 20 : 8) : 0) * dt;
    player.speed -= (braking ? 28 : player.speed * 0.48) * dt;
    if (nitro) { player.speed += 19 * dt; player.nitro = Math.max(0, player.nitro - 29 * dt); }
    else player.nitro = Math.min(100, player.nitro + 11 * dt);
    player.speed = THREE.MathUtils.clamp(player.speed, -9, maxSpeed);
    player.yaw += steering * dt * (0.7 + Math.min(Math.abs(player.speed) / 8, 1.7)) * Math.sign(player.speed || 1);
    player.x += Math.sin(player.yaw) * player.speed * dt;
    player.z += Math.cos(player.yaw) * player.speed * dt;
    const out = Math.abs(player.x) > cityLimit || Math.abs(player.z) > cityLimit;
    if (out) {
      player.x = THREE.MathUtils.clamp(player.x, -cityLimit, cityLimit);
      player.z = THREE.MathUtils.clamp(player.z, -cityLimit, cityLimit);
      player.speed *= -0.3;
    }
    if (inputs.jump) playerBody.position.y = Math.min(1.3, playerBody.position.y + dt * 2.2);
    else playerBody.position.y = Math.max(0, playerBody.position.y - dt * 2.8);
    playerBody.position.set(player.x, playerBody.position.y, player.z);
    playerBody.rotation.y = player.yaw;
    if (!player.inCar) {
      playerAvatar.position.set(player.x, 0, player.z);
      playerAvatar.rotation.y = player.yaw;
    }
    playerCar.userData.wheels.forEach((wheel, i) => {
      wheel.rotation.x += player.speed * dt * 1.8;
      if (i > 1) wheel.rotation.y = steering * 0.3;
    });

    vehicles.forEach((vehicle, i) => {
      const drift = Math.sin(clock.elapsedTime * 0.3 + i) * 0.7;
      vehicle.mesh.position.x += Math.sin(vehicle.yaw + drift) * vehicle.speed * dt;
      vehicle.mesh.position.z += Math.cos(vehicle.yaw + drift) * vehicle.speed * dt;
      if (Math.abs(vehicle.mesh.position.x) > 140 || Math.abs(vehicle.mesh.position.z) > 140) {
        vehicle.mesh.position.set(-110 + (i % 3) * 30, 0, -20 + i * 8);
      }
    });
    pedestrians.forEach((person, i) => {
      const fleeing = wanted > 0 && Math.hypot(person.position.x - player.x, person.position.z - player.z) < 20;
      person.position.x += Math.sin(clock.elapsedTime + i) * dt * (fleeing ? 5 : 0.6);
      person.position.z += Math.cos(clock.elapsedTime + i) * dt * (fleeing ? 5 : 0.6);
    });
    if (fired && shotCooldown <= 0) { fire(); shotCooldown = 0.22; }
    shotCooldown -= dt;
    projectiles.forEach(p => {
      if (p.life <= 0) return;
      p.mesh.position.addScaledVector(p.velocity, dt);
      p.life -= dt;
      for (const prop of explosiveProps) {
        if (prop.active && p.mesh.position.distanceTo(prop.mesh.position) < 2.2) {
          prop.active = false;
          prop.mesh.visible = false;
          burst(prop.mesh.position.x, 0.8, prop.mesh.position.z);
          score += 650;
          wanted = Math.min(5, Math.max(1, wanted + 1));
          p.life = 0;
          p.mesh.visible = false;
          break;
        }
      }
      if (p.life <= 0) {
        p.mesh.visible = false;
        if (Math.random() < 0.35) burst(p.mesh.position.x, 0.4, p.mesh.position.z);
      }
    });
    particles.forEach(p => {
      if (p.life <= 0) return;
      p.mesh.visible = true;
      p.mesh.position.addScaledVector(p.velocity, dt);
      p.velocity.y -= 9 * dt;
      p.life -= dt;
      p.mesh.scale.multiplyScalar(0.985);
      if (p.life <= 0) p.mesh.visible = false;
    });
    if (wanted > 0) {
      buildCops();
      cops.forEach((cop, i) => {
        cop.redLight.visible = Math.sin(clock.elapsedTime * 12) > 0;
        cop.blueLight.visible = !cop.redLight.visible;
        const dx = player.x - cop.mesh.position.x;
        const dz = player.z - cop.mesh.position.z;
        const distance = Math.max(0.01, Math.hypot(dx, dz));
        cop.yaw = Math.atan2(dx, dz);
        cop.speed = Math.min(24, cop.speed + dt * 11);
        cop.mesh.rotation.y = cop.yaw;
        cop.mesh.position.x += (dx / distance) * cop.speed * dt;
        cop.mesh.position.z += (dz / distance) * cop.speed * dt;
        if (distance < 4.2 && Math.random() < 0.025) {
          if (armor > 0) armor = Math.max(0, armor - 8);
          else health = Math.max(0, health - 8);
          player.speed *= 0.55;
          burst(player.x, 0.7, player.z);
        }
      });
      if (mode === "freeroam" && Math.random() < dt * 0.025) wanted = Math.max(0, wanted - 1);
    }

    if (mode === "streetrace" || mode === "rampage" || mode === "gangbrawl" || mode === "story") {
      missionClock -= dt;
      const route = mode === "story" ? storyRoutes[chapter - 1] : checkpoints;
      const target = route[checkpointIndex % route.length];
      if (Math.hypot(player.x - target.x, player.z - target.z) < 12) {
        checkpointIndex++;
        score += mode === "rampage" ? 150 : 250;
        if (mode === "streetrace" && checkpointIndex >= 4) checkpointIndex = 0;
        if (mode === "story" && checkpointIndex >= route.length) {
          checkpointIndex = 0;
          missionClock = 90;
          if (window.NativeGame) {
            window.NativeGame.chapterComplete(
              score,
              500,
              Math.min(5, chapter + 1),
              score > 4000 ? 3 : score > 1700 ? 2 : 1
            );
          }
        }
      }
      if (mode === "rampage" && fired) score += 4;
      if (missionClock <= 0) {
        missionClock = 90;
        checkpointIndex = 0;
        if (mode !== "story" && window.NativeGame) window.NativeGame.runComplete(score, 100);
      }
    }
    player.damage = 100 - health;
    const lookX = player.x - Math.sin(cameraYaw) * (player.inCar ? 12 : 7);
    const lookZ = player.z - Math.cos(cameraYaw) * (player.inCar ? 12 : 7);
    camera.position.set(lookX, 5 + cameraPitch * 15, lookZ);
    camera.lookAt(player.x, playerBody.position.y + 0.8, player.z);
    if (player.speed > 18 && quality !== "low" && Math.random() < 0.12) burst(player.x, 0.1, player.z - 1);
    if (health <= 0) {
      health = 100;
      armor = 75;
      player.x = 0; player.z = 0; player.speed = 0; playerCar.position.set(0, 0, 0);
      wanted = 0;
    }
    if (performance.now() - lastStats > 420) {
      lastStats = performance.now();
      if (window.NativeGame) window.NativeGame.stats(health, armor, wanted, score, districtAt(player.x, player.z), player.inCar);
    }
  }

  function frame() {
    if (disposed || document.hidden) return;
    const now = performance.now();
    const frameInterval = quality === "low" ? 1000 / 30 : 1000 / 45;
    if (now - lastFrameAt < frameInterval) {
      frameHandle = requestAnimationFrame(frame);
      return;
    }
    lastFrameAt = now;
    const dt = clock.getDelta();
    tick(dt);
    renderer.render(scene, camera);
    frameHandle = requestAnimationFrame(frame);
  }

  window.game = {
    input,
    setMode,
    setChapter,
    setQuality: applyQuality,
    dispose() {
      disposed = true;
      cancelAnimationFrame(frameHandle);
      renderer.dispose();
      Object.values(shared).forEach(item => item.dispose());
      Object.values(planes).forEach(item => item.dispose());
    }
  };
  initialize();
})();
