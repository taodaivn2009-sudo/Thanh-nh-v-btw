import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Compass, MapPin, Shield, Sparkles } from 'lucide-react';
import {
  WAYPOINT_ICONS,
  XP_OVERRIDE_TICKS,
  computeAzimuth,
  computeDistanceTier,
  computeNormalizedBarOffset,
  computeVerticalState,
  computeWaypointNormalizedOffset,
  getDeterministicBorderHex,
  isTargetVisibleServerSide,
  rgbIntToHex,
  shouldShowLocatorBar,
  tierToAlpha,
  tierToIconSize,
  yawToWorldAzimuthRad,
  type DimensionId,
  type HelmetDisguise,
  type SimPlayer,
  type SimWaypoint,
  type WaypointIconId,
} from '../lib/locatorMath';
import { WaypointManagerModal } from './WaypointManagerModal';

const INITIAL_PLAYERS: SimPlayer[] = [
  {
    id: 1,
    username: 'KhangBTW',
    x: 45,
    y: 64,
    z: -95,
    dimension: 0,
    alive: true,
    sneaking: false,
    invisible: false,
    helmet: 'iron_helmet',
    onlineSkinLoaded: true,
  },
  {
    id: 2,
    username: 'LinhSurvival',
    x: -78,
    y: 195,
    z: -168,
    dimension: 0,
    alive: true,
    sneaking: false,
    invisible: false,
    helmet: 'none',
    onlineSkinLoaded: false,
  },
  {
    id: 3,
    username: 'MinhNether',
    x: 92,
    y: 12,
    z: -245,
    dimension: 0,
    alive: true,
    sneaking: false,
    invisible: false,
    helmet: 'none',
    onlineSkinLoaded: true,
  },
  {
    id: 4,
    username: 'QuangMiner',
    x: 10,
    y: 58,
    z: -70,
    dimension: -1,
    alive: true,
    sneaking: false,
    invisible: false,
    helmet: 'none',
    onlineSkinLoaded: false,
  },
];

const INITIAL_WAYPOINTS: SimWaypoint[] = [
  {
    id: 'wp-home',
    name: 'Nhà chính',
    x: 22,
    y: 64,
    z: -80,
    dimension: 0,
    iconType: 'HOUSE',
    colorRGB: 0xf59e0b,
    visible: true,
  },
  {
    id: 'wp-iron-mine',
    name: 'Mỏ sắt tầng 12',
    x: -55,
    y: 12,
    z: -120,
    dimension: 0,
    iconType: 'PICKAXE',
    colorRGB: 0x06b6d4,
    visible: true,
  },
  {
    id: 'wp-portal',
    name: 'Cổng Nether',
    x: 68,
    y: 70,
    z: -240,
    dimension: 0,
    iconType: 'STAR',
    colorRGB: 0xa855f7,
    visible: true,
  },
  {
    id: 'wp-fortress',
    name: 'Pháo đài Nether',
    x: -20,
    y: 66,
    z: -90,
    dimension: -1,
    iconType: 'FLAG',
    colorRGB: 0xef4444,
    visible: true,
  },
];

const HELMET_OPTIONS: { value: HelmetDisguise; label: string }[] = [
  { value: 'none', label: 'Không đội mũ' },
  { value: 'iron_helmet', label: 'Mũ sắt (Hiện)' },
  { value: 'carved_pumpkin_btw', label: 'Bí ngô khắc BTW (Ẩn)' },
  { value: 'fresh_pumpkin_btw', label: 'Bí ngô tươi BTW (Ẩn)' },
  { value: 'jack_o_lantern_btw', label: 'Đèn bí ngô BTW (Ẩn)' },
  { value: 'mob_skull', label: 'Đầu Mob / Skull (Ẩn)' },
];

export function HudSimulator() {
  const [yawDeg, setYawDeg] = useState<number>(180); // Facing North (-Z) where sample targets sit
  const [dimension, setDimension] = useState<DimensionId>(0);
  const [gameruleEnabled, setGameruleEnabled] = useState<boolean>(true);
  const [xpLevel, setXpLevel] = useState<number>(7);
  const [xpProgress, setXpProgress] = useState<number>(0.42);
  const [xpOverrideTicks, setXpOverrideTicks] = useState<number>(0);
  const [players, setPlayers] = useState<SimPlayer[]>(INITIAL_PLAYERS);
  const [waypoints, setWaypoints] = useState<SimWaypoint[]>(INITIAL_WAYPOINTS);
  const [wpModalOpen, setWpModalOpen] = useState<boolean>(false);

  // Observer coordinates (used locally for angle simulation)
  const observerPos = useRef({ x: 0, y: 64, z: 0 });

  // Countdown xpOverrideTimer at 20 ticks/sec (50ms per tick)
  useEffect(() => {
    if (xpOverrideTicks <= 0) return;
    const timer = window.setInterval(() => {
      setXpOverrideTicks((prev) => (prev <= 1 ? 0 : prev - 1));
    }, 50);
    return () => window.clearInterval(timer);
  }, [xpOverrideTicks > 0]);

  // Keyboard shortcuts: B opens GuiWaypointManager; A/D or Left/Right rotates player yaw
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const target = e.target as HTMLElement | null;
      const inInput =
        target && (target.tagName === 'INPUT' || target.tagName === 'TEXTAREA' || target.tagName === 'SELECT');
      if (inInput) return;

      if (e.key === 'b' || e.key === 'B') {
        e.preventDefault();
        setWpModalOpen((open) => !open);
      } else if (e.key === 'Escape' && wpModalOpen) {
        setWpModalOpen(false);
      } else if (!wpModalOpen && (e.key === 'ArrowLeft' || e.key === 'a' || e.key === 'A')) {
        setYawDeg((y) => {
          let next = y - 6;
          if (next < -180) next += 360;
          return next;
        });
      } else if (!wpModalOpen && (e.key === 'ArrowRight' || e.key === 'd' || e.key === 'D')) {
        setYawDeg((y) => {
          let next = y + 6;
          if (next > 180) next -= 360;
          return next;
        });
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [wpModalOpen]);

  const lookAzimuthRad = useMemo(() => yawToWorldAzimuthRad(yawDeg), [yawDeg]);

  // 100% server-side filtered targets
  const syncedPlayers = useMemo(() => {
    return players
      .filter((p) => isTargetVisibleServerSide(dimension, true, gameruleEnabled, p))
      .map((p) => {
        const dx = p.x - observerPos.current.x;
        const dy = p.y - observerPos.current.y;
        const dz = p.z - observerPos.current.z;
        const azimuth = computeAzimuth(dx, dz);
        const tier = computeDistanceTier(dx, dy, dz);
        const vertical = computeVerticalState(dx, dy, dz);
        const normOffset = computeNormalizedBarOffset(azimuth, lookAzimuthRad);
        return { player: p, azimuth, tier, vertical, normOffset };
      });
  }, [players, dimension, gameruleEnabled, lookAzimuthRad]);

  // Client-side visible waypoints in current dimension
  const activeWaypoints = useMemo(() => {
    return waypoints
      .filter((w) => w.dimension === dimension && w.visible)
      .map((w) => {
        const dx = w.x - observerPos.current.x;
        const dy = w.y - observerPos.current.y;
        const dz = w.z - observerPos.current.z;
        const tier = computeDistanceTier(dx, dy, dz);
        const vertical = computeVerticalState(dx, dy, dz);
        const normOffset = computeWaypointNormalizedOffset(dx, dz, lookAzimuthRad);
        return { waypoint: w, tier, vertical, normOffset };
      });
  }, [waypoints, dimension, lookAzimuthRad]);

  const locatorVisible = shouldShowLocatorBar(
    xpOverrideTicks,
    syncedPlayers.length,
    activeWaypoints.length
  );

  const handleGainXp = () => {
    setXpOverrideTicks(XP_OVERRIDE_TICKS);
    setXpProgress((prev) => {
      const next = prev + 0.24;
      if (next >= 1) {
        setXpLevel((lvl) => lvl + 1);
        return next - 1;
      }
      return next;
    });
  };

  const handleAddWaypoint = (name: string, iconType: WaypointIconId, colorRGB: number) => {
    // Place newly saved waypoint slightly ahead of player's current look angle for immediate visual feedback
    const dist = 42;
    const wx = observerPos.current.x + Math.cos(lookAzimuthRad) * dist;
    const wz = observerPos.current.z + Math.sin(lookAzimuthRad) * dist;
    const newWp: SimWaypoint = {
      id: `wp-${Date.now()}`,
      name,
      x: Math.round(wx),
      y: observerPos.current.y,
      z: Math.round(wz),
      dimension,
      iconType,
      colorRGB,
      visible: true,
    };
    setWaypoints((prev) => [...prev, newWp]);
  };

  const handleToggleWaypoint = (id: string) => {
    setWaypoints((prev) =>
      prev.map((w) => (w.id === id ? { ...w, visible: !w.visible } : w))
    );
  };

  const handleDeleteWaypoint = (id: string) => {
    setWaypoints((prev) => prev.filter((w) => w.id !== id));
  };

  const updatePlayer = (id: number, patch: Partial<SimPlayer>) => {
    setPlayers((prev) => prev.map((p) => (p.id === id ? { ...p, ...patch } : p)));
  };

  const BAR_SCALE = 3; // 182x5 MC px -> 546x15 CSS px
  const BAR_W = 182 * BAR_SCALE;
  const BAR_H = 5 * BAR_SCALE;
  const USABLE_HALF_SPAN = (182 * 0.5 - 4) * BAR_SCALE;

  const cardinalLabel = useMemo(() => {
    const norm = ((yawDeg % 360) + 360) % 360;
    if (norm >= 315 || norm < 45) return 'Nam (+Z)';
    if (norm >= 45 && norm < 135) return 'Tây (-X)';
    if (norm >= 135 && norm < 225) return 'Bắc (-Z)';
    return 'Đông (+X)';
  }, [yawDeg]);

  return (
    <div className="space-y-6">
      {/* Primary Interactive Viewport: Live Minecraft 1.6.4 + BTW CE HUD */}
      <section className="grid grid-cols-1 gap-6 lg:grid-cols-12 items-stretch">
        <div className="lg:col-span-8 flex flex-col justify-between border border-slate-800 bg-slate-900/80 p-5">
          <div className="flex flex-wrap items-center justify-between gap-3 border-b border-slate-800 pb-4">
            <div className="min-w-0">
              <h1 className="text-base font-semibold text-slate-100">
                Mô phỏng HUD Minecraft 1.6.4 · BTW CE 3.1.1
              </h1>
              <p className="text-xs text-slate-400">
                Z-Order: Nền 182×5 · Điểm định vị · Đầu skin người chơi
              </p>
            </div>
            <div className="flex shrink-0 items-center gap-2">
              <button
                type="button"
                onClick={handleGainXp}
                className="inline-flex items-center gap-1.5 border border-emerald-700/60 bg-emerald-950/50 px-3 py-1.5 text-xs font-medium text-emerald-300 hover:bg-emerald-900/50 transition-colors whitespace-nowrap"
              >
                <Sparkles className="h-3.5 w-3.5" />
                <span>Nhận XP (+15)</span>
              </button>
              <button
                type="button"
                onClick={() => setWpModalOpen(true)}
                className="inline-flex items-center gap-1.5 bg-amber-500 px-3.5 py-1.5 text-xs font-semibold text-slate-950 hover:bg-amber-400 transition-colors whitespace-nowrap"
              >
                <MapPin className="h-3.5 w-3.5" />
                <span>Quản lý Điểm Định Vị (B)</span>
              </button>
            </div>
          </div>

          {/* Authentic MC 1.6.4 + BTW CE Viewport Canvas */}
          <div
            data-testid="hud-viewport"
            data-mode={locatorVisible ? 'locator' : 'xp'}
            className="relative my-5 flex min-h-[300px] flex-col items-center justify-end overflow-hidden border border-slate-800 bg-gradient-to-b from-slate-900 via-[#16202e] to-[#0f1722] px-4 pb-6 pt-8"
          >
            {/* Subtle Minecraft sky/horizon + crosshair */}
            <div className="pointer-events-none absolute inset-x-0 top-1/2 h-px bg-slate-700/20" />
            <div className="pointer-events-none absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-1/2">
              <div className="h-4 w-0.5 bg-slate-200/70" />
              <div className="absolute left-1/2 top-1/2 h-0.5 w-4 -translate-x-1/2 -translate-y-1/2 bg-slate-200/70" />
            </div>

            {/* Top-left clean contextual caption */}
            <div className="absolute left-4 top-3.5 flex items-center gap-2 text-xs text-slate-400 font-mono tabular-nums">
              <span>Yaw: {yawDeg}° ({cardinalLabel})</span>
              <span aria-hidden="true">·</span>
              <span>FOV: 120°</span>
              <span aria-hidden="true">·</span>
              <span>
                {locatorVisible
                  ? 'HUD: Thanh Định Vị'
                  : xpOverrideTicks > 0
                  ? `HUD: Thanh XP (${(xpOverrideTicks / 20).toFixed(1)}s)`
                  : 'HUD: Thanh XP (Trống mục tiêu)'}
              </span>
            </div>

            {/* BTW CE Status Area above HUD (Untouched by surgical Mixin) */}
            <div className="w-full max-w-[546px] space-y-2.5">
              <div className="flex items-center justify-between text-xs font-mono">
                <span className="text-rose-400">HP 16/20 · Armor 6</span>
                <span className="text-amber-300 font-medium">Peckish · Gloom: Safe (BTW HUD giữ nguyên)</span>
              </div>

              {/* Exact 182x5 Slot: Swaps between Locator Bar and Vanilla XP Bar */}
              <div className="relative mx-auto flex items-center justify-center" style={{ width: BAR_W, height: 34 }}>
                {locatorVisible ? (
                  <div
                    data-testid="locator-bar-active"
                    className="relative select-none"
                    style={{ width: BAR_W, height: BAR_H }}
                  >
                    {/* Layer 1: Authentic 182x5 PNG Background */}
                    <img
                      src="/api/texture/locator_bar_bg.png"
                      alt="Locator Bar background"
                      className="pixelated block h-full w-full"
                    />

                    {/* Layer 2: Personal Waypoints FIRST */}
                    {activeWaypoints.map(({ waypoint, tier, vertical, normOffset }) => {
                      if (normOffset === null) return null;
                      const sizePx = tierToIconSize(tier) * BAR_SCALE;
                      const alpha = tierToAlpha(tier);
                      const centerX = BAR_W / 2 + normOffset * USABLE_HALF_SPAN;
                      const iconMeta = WAYPOINT_ICONS.find((i) => i.id === waypoint.iconType) ?? WAYPOINT_ICONS[0];
                      const hex = rgbIntToHex(waypoint.colorRGB);

                      return (
                        <div
                          key={waypoint.id}
                          title={`${waypoint.name} (Tier ${tier})`}
                          className="absolute top-1/2 -translate-x-1/2 -translate-y-1/2 transition-transform duration-75"
                          style={{ left: centerX, opacity: alpha, zIndex: 10 }}
                        >
                          {vertical === 1 && (
                            <img
                              src="/api/texture/arrow_up.png"
                              alt="Above"
                              className="pixelated mx-auto mb-0.5 block"
                              style={{ width: 5 * BAR_SCALE, height: 3 * BAR_SCALE }}
                            />
                          )}
                          <div
                            className="flex items-center justify-center border border-black/90 bg-slate-950/90"
                            style={{ width: sizePx + 4, height: sizePx + 4 }}
                          >
                            <span
                              className="block"
                              style={{
                                width: sizePx,
                                height: sizePx,
                                backgroundColor: hex,
                                WebkitMaskImage: `url(${iconMeta.texture})`,
                                maskImage: `url(${iconMeta.texture})`,
                                WebkitMaskSize: 'contain',
                                maskSize: 'contain',
                                WebkitMaskRepeat: 'no-repeat',
                                maskRepeat: 'no-repeat',
                                WebkitMaskPosition: 'center',
                                maskPosition: 'center',
                              }}
                            />
                          </div>
                          {vertical === -1 && (
                            <img
                              src="/api/texture/arrow_down.png"
                              alt="Below"
                              className="pixelated mx-auto mt-0.5 block"
                              style={{ width: 5 * BAR_SCALE, height: 3 * BAR_SCALE }}
                            />
                          )}
                        </div>
                      );
                    })}

                    {/* Layer 3: Remote Player Skin Heads LAST (Highest Z-Order) */}
                    {syncedPlayers.map(({ player, tier, vertical, normOffset }) => {
                      if (normOffset === null) return null;
                      const sizePx = tierToIconSize(tier) * BAR_SCALE;
                      const alpha = tierToAlpha(tier);
                      const centerX = BAR_W / 2 + normOffset * USABLE_HALF_SPAN;
                      const borderColor = player.onlineSkinLoaded
                        ? '#000000'
                        : getDeterministicBorderHex(player.username);

                      return (
                        <div
                          key={player.id}
                          title={`${player.username} (Tier ${tier})`}
                          className="absolute top-1/2 -translate-x-1/2 -translate-y-1/2 transition-all duration-150"
                          style={{ left: centerX, opacity: alpha, zIndex: 20 }}
                        >
                          {vertical === 1 && (
                            <img
                              src="/api/texture/arrow_up.png"
                              alt="Player above"
                              className="pixelated mx-auto mb-0.5 block"
                              style={{ width: 5 * BAR_SCALE, height: 3 * BAR_SCALE }}
                            />
                          )}
                          <div
                            className="relative overflow-hidden bg-slate-950"
                            style={{
                              width: sizePx + 4,
                              height: sizePx + 4,
                              border: `2px solid ${borderColor}`,
                            }}
                          >
                            <img
                              src="/api/texture/steve_head.png"
                              alt={`${player.username} head`}
                              className="pixelated block h-full w-full"
                              style={
                                player.onlineSkinLoaded
                                  ? {
                                      filter: `hue-rotate(${(player.id * 57) % 360}deg) saturate(1.15)`,
                                    }
                                  : undefined
                              }
                            />
                          </div>
                          {vertical === -1 && (
                            <img
                              src="/api/texture/arrow_down.png"
                              alt="Player below"
                              className="pixelated mx-auto mt-0.5 block"
                              style={{ width: 5 * BAR_SCALE, height: 3 * BAR_SCALE }}
                            />
                          )}
                        </div>
                      );
                    })}
                  </div>
                ) : (
                  /* Vanilla 1.6.4 XP Bar + Level Number during xpOverrideTimer or empty state */
                  <div
                    data-testid="xp-bar-active"
                    className="relative flex flex-col items-center"
                    style={{ width: BAR_W }}
                  >
                    <span className="mb-0.5 font-mono text-sm font-bold text-[#80ff20] drop-shadow-[0_1px_1px_rgba(0,0,0,0.95)] tabular-nums">
                      {xpLevel}
                    </span>
                    <div
                      className="w-full overflow-hidden border border-black bg-[#1b2419]"
                      style={{ height: BAR_H }}
                    >
                      <div
                        className="h-full bg-[#7be328] transition-all duration-150"
                        style={{ width: `${Math.round(xpProgress * 100)}%` }}
                      />
                    </div>
                  </div>
                )}
              </div>

              {/* Classic 9-Slot Hotbar visual anchor */}
              <div className="mx-auto grid grid-cols-9 border-2 border-slate-700 bg-slate-950/90" style={{ width: BAR_W }}>
                {Array.from({ length: 9 }).map((_, idx) => (
                  <div
                    key={idx}
                    className={`h-11 border-r border-slate-800 last:border-r-0 flex items-center justify-center font-mono text-[11px] ${
                      idx === 0 ? 'ring-2 ring-inset ring-slate-200 bg-slate-800/80 text-slate-200' : 'text-slate-600'
                    }`}
                  >
                    {idx + 1}
                  </div>
                ))}
              </div>
            </div>
          </div>

          {/* Yaw Slider & Dimension / Gamerule Bar */}
          <div className="grid grid-cols-1 gap-4 border-t border-slate-800 pt-4 sm:grid-cols-12 items-center">
            <div className="sm:col-span-6 space-y-1.5">
              <div className="flex items-center justify-between text-xs">
                <label htmlFor="yaw-slider" className="font-medium text-slate-300">
                  Hướng nhìn người chơi (A / D hoặc kéo thanh)
                </label>
                <span className="font-mono tabular-nums text-amber-400">{yawDeg}°</span>
              </div>
              <input
                id="yaw-slider"
                type="range"
                min={-180}
                max={180}
                step={1}
                value={yawDeg}
                onChange={(e) => setYawDeg(Number(e.target.value))}
                className="w-full accent-amber-500"
              />
            </div>

            <div className="sm:col-span-3">
              <label htmlFor="dim-select" className="mb-1 block text-xs font-medium text-slate-400">
                Chiều không gian
              </label>
              <select
                id="dim-select"
                value={dimension}
                onChange={(e) => setDimension(Number(e.target.value) as DimensionId)}
                className="w-full border border-slate-700 bg-slate-950 px-2.5 py-1.5 text-xs text-slate-100 focus:border-amber-500 focus:outline-none"
              >
                <option value={0}>Overworld (0)</option>
                <option value={-1}>The Nether (-1)</option>
                <option value={1}>The End (1)</option>
              </select>
            </div>

            <div className="sm:col-span-3">
              <span className="mb-1 block text-xs font-medium text-slate-400">
                /gamerule locatorBar
              </span>
              <button
                type="button"
                onClick={() => setGameruleEnabled((v) => !v)}
                className={`w-full border px-3 py-1.5 text-xs font-mono font-medium transition-colors whitespace-nowrap ${
                  gameruleEnabled
                    ? 'border-emerald-700 bg-emerald-950/50 text-emerald-300 hover:bg-emerald-900/50'
                    : 'border-rose-800 bg-rose-950/50 text-rose-300 hover:bg-rose-900/50'
                }`}
              >
                locatorBar = {gameruleEnabled ? 'true' : 'false'}
              </button>
            </div>
          </div>
        </div>

        {/* Right Panel: Top-Down 120° FOV Cone Visualizer */}
        <div className="lg:col-span-4 flex flex-col justify-between border border-slate-800 bg-slate-900/80 p-5">
          <div className="border-b border-slate-800 pb-3">
            <div className="flex items-center gap-2">
              <Compass className="h-4 w-4 text-amber-400" />
              <h2 className="text-sm font-semibold text-slate-100">Góc quét 120° & 4 Mốc Khoảng Cách</h2>
            </div>
            <p className="mt-1 text-xs text-slate-400">
              Server chỉ gửi azimuth, tier (0–3) và verticalState — tuyệt đối không gửi tọa độ thô.
            </p>
          </div>

          <div className="my-4 flex items-center justify-center">
            <svg viewBox="-160 -160 320 320" className="h-64 w-64" aria-label="120-degree FOV radar diagram">
              {/* Distance tier rings: 179, 230, 281 scaled */}
              <circle cx="0" cy="0" r="140" fill="#0b111b" stroke="#1e293b" strokeWidth="1" />
              <circle cx="0" cy="0" r="110" fill="none" stroke="#1e293b" strokeDasharray="3 3" />
              <circle cx="0" cy="0" r="80" fill="none" stroke="#334155" strokeDasharray="3 3" />
              <text x="4" y="-83" fill="#64748b" fontSize="9" fontFamily="JetBrains Mono">179b</text>
              <text x="4" y="-113" fill="#64748b" fontSize="9" fontFamily="JetBrains Mono">230b</text>
              <text x="4" y="-143" fill="#64748b" fontSize="9" fontFamily="JetBrains Mono">281b</text>

              {/* 120-degree FOV cone */}
              {(() => {
                const a1 = lookAzimuthRad - (60 * Math.PI) / 180;
                const a2 = lookAzimuthRad + (60 * Math.PI) / 180;
                const r = 140;
                const x1 = Math.cos(a1) * r;
                const y1 = Math.sin(a1) * r;
                const x2 = Math.cos(a2) * r;
                const y2 = Math.sin(a2) * r;
                return (
                  <path
                    d={`M 0 0 L ${x1.toFixed(1)} ${y1.toFixed(1)} A ${r} ${r} 0 0 1 ${x2.toFixed(1)} ${y2.toFixed(1)} Z`}
                    fill="rgba(245, 158, 11, 0.12)"
                    stroke="rgba(245, 158, 11, 0.45)"
                    strokeWidth="1"
                  />
                );
              })()}

              {/* Center look ray */}
              <line
                x1="0"
                y1="0"
                x2={(Math.cos(lookAzimuthRad) * 140).toFixed(1)}
                y2={(Math.sin(lookAzimuthRad) * 140).toFixed(1)}
                stroke="#f59e0b"
                strokeWidth="1.25"
                strokeDasharray="4 3"
              />

              {/* Waypoints plotted */}
              {activeWaypoints.map(({ waypoint }) => {
                const sx = Math.max(-132, Math.min(132, waypoint.x * 0.48));
                const sz = Math.max(-132, Math.min(132, waypoint.z * 0.48));
                return (
                  <g key={waypoint.id}>
                    <rect
                      x={sx - 4}
                      y={sz - 4}
                      width="8"
                      height="8"
                      fill={rgbIntToHex(waypoint.colorRGB)}
                      stroke="#020617"
                      strokeWidth="1"
                    />
                  </g>
                );
              })}

              {/* Synced players plotted */}
              {syncedPlayers.map(({ player }) => {
                const sx = Math.max(-132, Math.min(132, player.x * 0.48));
                const sz = Math.max(-132, Math.min(132, player.z * 0.48));
                return (
                  <g key={player.id}>
                    <circle
                      cx={sx}
                      cy={sz}
                      r="5"
                      fill="#f8fafc"
                      stroke={player.onlineSkinLoaded ? '#020617' : getDeterministicBorderHex(player.username)}
                      strokeWidth="2"
                    />
                  </g>
                );
              })}

              {/* Observer at center */}
              <circle cx="0" cy="0" r="4" fill="#f59e0b" />
            </svg>
          </div>

          <div className="space-y-1.5 border-t border-slate-800 pt-3 text-xs text-slate-400">
            <div className="flex justify-between font-mono tabular-nums">
              <span>Mục tiêu đồng bộ từ Server</span>
              <span className="text-slate-100">{syncedPlayers.length} người chơi</span>
            </div>
            <div className="flex justify-between font-mono tabular-nums">
              <span>Điểm định vị đang bật (Dim {dimension})</span>
              <span className="text-slate-100">{activeWaypoints.length} điểm</span>
            </div>
            <div className="flex justify-between font-mono tabular-nums">
              <span>Chu kỳ quét Server</span>
              <span className="text-slate-100">5 ticks (4 lần/giây)</span>
            </div>
          </div>
        </div>
      </section>

      {/* Server-Side Stealth & BTW Disguise Filter Matrix */}
      <section className="border border-slate-800 bg-slate-900/80 p-5">
        <div className="mb-4 flex flex-wrap items-center justify-between gap-2 border-b border-slate-800 pb-3">
          <div className="flex items-center gap-2">
            <Shield className="h-4 w-4 text-amber-400" />
            <h2 className="text-sm font-semibold text-slate-100">
              Bộ lọc Ẩn mình 100% phía Server (PlayerVisibilityFilter)
            </h2>
          </div>
          <p className="text-xs text-slate-400">
            Bật Sneak, Tàng hình, Đầu mob hoặc Bí ngô khắc BTW CE 3.1.1 để kiểm chứng loại bỏ ngay khỏi gói Sync
          </p>
        </div>

        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-800 text-slate-400">
                <th className="py-2 pr-4 font-medium">Người chơi</th>
                <th className="py-2 pr-4 font-medium">Trạng thái gói Sync</th>
                <th className="py-2 pr-4 font-medium">Ô mũ giáp (armorInventory[3])</th>
                <th className="py-2 pr-4 font-medium">Ẩn mình</th>
                <th className="py-2 font-medium">Skin Cache</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/80">
              {players.map((p) => {
                const visible = isTargetVisibleServerSide(dimension, true, gameruleEnabled, p);
                const dx = p.x - observerPos.current.x;
                const dy = p.y - observerPos.current.y;
                const dz = p.z - observerPos.current.z;
                const tier = computeDistanceTier(dx, dy, dz);
                const vertical = computeVerticalState(dx, dy, dz);
                return (
                  <tr key={p.id} className="hover:bg-slate-800/40">
                    <td className="py-2.5 pr-4 font-medium text-slate-100 whitespace-nowrap">
                      {p.username}{' '}
                      <span className="font-mono text-slate-500">· Dim {p.dimension}</span>
                    </td>
                    <td className="py-2.5 pr-4 font-mono tabular-nums whitespace-nowrap">
                      {visible ? (
                        <span className="text-emerald-400">
                          Gửi Sync · Tier {tier} ({tierToIconSize(tier)}×{tierToIconSize(tier)}px)
                          {vertical === 1 ? ' ↑' : vertical === -1 ? ' ↓' : ''}
                        </span>
                      ) : (
                        <span className="text-rose-400">Đã lọc (Không gửi)</span>
                      )}
                    </td>
                    <td className="py-2.5 pr-4">
                      <select
                        aria-label={`Mũ giáp của ${p.username}`}
                        value={p.helmet}
                        onChange={(e) =>
                          updatePlayer(p.id, { helmet: e.target.value as HelmetDisguise })
                        }
                        className="border border-slate-700 bg-slate-950 px-2 py-1 text-xs text-slate-200 focus:border-amber-500 focus:outline-none"
                      >
                        {HELMET_OPTIONS.map((opt) => (
                          <option key={opt.value} value={opt.value}>
                            {opt.label}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td className="py-2.5 pr-4 whitespace-nowrap">
                      <div className="flex items-center gap-2">
                        <button
                          type="button"
                          onClick={() => updatePlayer(p.id, { sneaking: !p.sneaking })}
                          className={`border px-2 py-1 text-xs transition-colors ${
                            p.sneaking
                              ? 'border-amber-600 bg-amber-950/60 text-amber-300'
                              : 'border-slate-700 bg-slate-950 text-slate-400 hover:text-slate-200'
                          }`}
                        >
                          Sneak
                        </button>
                        <button
                          type="button"
                          onClick={() => updatePlayer(p.id, { invisible: !p.invisible })}
                          className={`border px-2 py-1 text-xs transition-colors ${
                            p.invisible
                              ? 'border-amber-600 bg-amber-950/60 text-amber-300'
                              : 'border-slate-700 bg-slate-950 text-slate-400 hover:text-slate-200'
                          }`}
                        >
                          Tàng hình
                        </button>
                      </div>
                    </td>
                    <td className="py-2.5 whitespace-nowrap">
                      <button
                        type="button"
                        onClick={() =>
                          updatePlayer(p.id, { onlineSkinLoaded: !p.onlineSkinLoaded })
                        }
                        className="border border-slate-700 bg-slate-950 px-2 py-1 text-xs text-slate-300 hover:bg-slate-800"
                      >
                        {p.onlineSkinLoaded ? 'Minotar Helm' : 'Steve + Viền màu'}
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      </section>

      <WaypointManagerModal
        open={wpModalOpen}
        dimension={dimension}
        waypoints={waypoints}
        onClose={() => setWpModalOpen(false)}
        onAddWaypoint={handleAddWaypoint}
        onToggleVisibility={handleToggleWaypoint}
        onDeleteWaypoint={handleDeleteWaypoint}
      />
    </div>
  );
}
