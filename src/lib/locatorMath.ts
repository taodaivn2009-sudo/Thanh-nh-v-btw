/**
 * Pure TypeScript mirror of ServerProtocol.java, PlayerVisibilityFilter.java,
 * LocatorMath.java, and SkinHeadManager.getDeterministicBorderColorRGB.
 * Used both by the interactive HUD Simulator and deterministic unit tests.
 */

export type DimensionId = 0 | -1 | 1;
export type DistanceTier = 0 | 1 | 2 | 3;
export type VerticalState = -1 | 0 | 1;
export type WaypointIconId = 'HOUSE' | 'PICKAXE' | 'STAR' | 'FLAG';
export type HelmetDisguise =
  | 'none'
  | 'carved_pumpkin_btw'
  | 'fresh_pumpkin_btw'
  | 'jack_o_lantern_btw'
  | 'vanilla_pumpkin'
  | 'mob_skull'
  | 'iron_helmet';

export interface SimPlayer {
  id: number;
  username: string;
  x: number;
  y: number;
  z: number;
  dimension: DimensionId;
  alive: boolean;
  sneaking: boolean;
  invisible: boolean;
  helmet: HelmetDisguise;
  onlineSkinLoaded: boolean;
}

export interface SimWaypoint {
  id: string;
  name: string;
  x: number;
  y: number;
  z: number;
  dimension: DimensionId;
  iconType: WaypointIconId;
  colorRGB: number;
  visible: boolean;
}

export interface WaypointColorPreset {
  id: string;
  label: string;
  rgb: number;
  hex: string;
}

export const WAYPOINT_COLORS: WaypointColorPreset[] = [
  { id: 'red', label: 'Đỏ / Crimson', rgb: 0xef4444, hex: '#EF4444' },
  { id: 'amber', label: 'Vàng cam / Amber', rgb: 0xf59e0b, hex: '#F59E0B' },
  { id: 'emerald', label: 'Xanh lá / Emerald', rgb: 0x22c55e, hex: '#22C55E' },
  { id: 'cyan', label: 'Xanh ngọc / Cyan', rgb: 0x06b6d4, hex: '#06B6D4' },
  { id: 'blue', label: 'Xanh dương / Cobalt', rgb: 0x3b82f6, hex: '#3B82F6' },
  { id: 'violet', label: 'Tím / Violet', rgb: 0xa855f7, hex: '#A855F7' },
  { id: 'pink', label: 'Hồng / Magenta', rgb: 0xec4899, hex: '#EC4899' },
  { id: 'white', label: 'Trắng / White', rgb: 0xf8fafc, hex: '#F8FAFC' },
];

export const WAYPOINT_ICONS: { id: WaypointIconId; label: string; texture: string }[] = [
  { id: 'HOUSE', label: 'Nhà (House)', texture: '/api/texture/waypoint_house.png' },
  { id: 'PICKAXE', label: 'Mỏ (Pickaxe)', texture: '/api/texture/waypoint_pickaxe.png' },
  { id: 'STAR', label: 'Ngôi sao (Star)', texture: '/api/texture/waypoint_star.png' },
  { id: 'FLAG', label: 'Cờ (Flag)', texture: '/api/texture/waypoint_flag.png' },
];

export const FOV_HALF_RAD = (60 * Math.PI) / 180;
export const VERTICAL_THRESHOLD_RAD = (30 * Math.PI) / 180;
export const WAYPOINT_CENTER_RADIUS = 3.0;
export const XP_OVERRIDE_TICKS = 100;

export function wrapRadians(rad: number): number {
  let wrapped = rad % (Math.PI * 2);
  if (wrapped > Math.PI) wrapped -= Math.PI * 2;
  else if (wrapped < -Math.PI) wrapped += Math.PI * 2;
  return wrapped;
}

export function yawToWorldAzimuthRad(rotationYawDeg: number): number {
  return wrapRadians((rotationYawDeg * Math.PI) / 180 + Math.PI * 0.5);
}

export function computeAzimuth(dx: number, dz: number): number {
  return Math.atan2(dz, dx);
}

export function lerpAngleRad(currentRad: number, targetRad: number, alpha: number): number {
  const clamped = Math.max(0, Math.min(1, alpha));
  const diff = wrapRadians(targetRad - currentRad);
  return wrapRadians(currentRad + diff * clamped);
}

export function computeNormalizedBarOffset(targetAzimuthRad: number, lookAzimuthRad: number): number | null {
  const delta = wrapRadians(targetAzimuthRad - lookAzimuthRad);
  if (Math.abs(delta) > FOV_HALF_RAD) {
    return null;
  }
  return delta / FOV_HALF_RAD;
}

export function computeWaypointNormalizedOffset(dx: number, dz: number, lookAzimuthRad: number): number | null {
  const horizDist = Math.hypot(dx, dz);
  if (horizDist < WAYPOINT_CENTER_RADIUS) {
    return 0;
  }
  return computeNormalizedBarOffset(Math.atan2(dz, dx), lookAzimuthRad);
}

export function computeDistanceTier(dx: number, dy: number, dz: number): DistanceTier {
  const dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
  if (dist < 179) return 0;
  if (dist < 230) return 1;
  if (dist < 281) return 2;
  return 3;
}

export function computeVerticalState(dx: number, dy: number, dz: number): VerticalState {
  const horizDist = Math.hypot(dx, dz);
  if (horizDist < 0.001) {
    if (dy > 2.0) return 1;
    if (dy < -2.0) return -1;
    return 0;
  }
  const pitch = Math.atan2(dy, horizDist);
  if (pitch > VERTICAL_THRESHOLD_RAD) return 1;
  if (pitch < -VERTICAL_THRESHOLD_RAD) return -1;
  return 0;
}

export function tierToIconSize(tier: DistanceTier): number {
  if (tier === 0) return 9;
  if (tier === 1) return 8;
  if (tier === 2) return 7;
  return 6;
}

export function tierToAlpha(tier: DistanceTier): number {
  if (tier === 0) return 1.0;
  if (tier === 1) return 0.9;
  if (tier === 2) return 0.8;
  return 0.7;
}

export function isDisguiseHelmet(helmet: HelmetDisguise): boolean {
  return (
    helmet === 'carved_pumpkin_btw' ||
    helmet === 'fresh_pumpkin_btw' ||
    helmet === 'jack_o_lantern_btw' ||
    helmet === 'vanilla_pumpkin' ||
    helmet === 'mob_skull'
  );
}

export function isTargetVisibleServerSide(
  observerDim: DimensionId,
  observerAlive: boolean,
  gameruleLocatorBar: boolean,
  target: SimPlayer
): boolean {
  if (!gameruleLocatorBar) return false;
  if (!observerAlive || !target.alive) return false;
  if (target.dimension !== observerDim) return false;
  if (target.sneaking) return false;
  if (target.invisible) return false;
  if (isDisguiseHelmet(target.helmet)) return false;
  return true;
}

export function shouldShowLocatorBar(
  xpOverrideTimer: number,
  visibleServerTargetsCount: number,
  visibleWaypointsInDimensionCount: number
): boolean {
  if (xpOverrideTimer > 0) return false;
  return visibleServerTargetsCount > 0 || visibleWaypointsInDimensionCount > 0;
}

export function getDeterministicBorderHex(username: string): string {
  if (!username) return '#E6A532';
  let hash = 216613626;
  for (let i = 0; i < username.length; i++) {
    hash ^= username.charCodeAt(i);
    hash = Math.imul(hash, 16777619);
  }
  const hue = (hash & 0x7fffffff) % 360;
  const s = 0.78;
  const v = 0.96;
  const c = v * s;
  const x = c * (1 - Math.abs(((hue / 60) % 2) - 1));
  const m = v - c;
  let r = 0, g = 0, b = 0;
  if (hue < 60) { r = c; g = x; }
  else if (hue < 120) { r = x; g = c; }
  else if (hue < 180) { g = c; b = x; }
  else if (hue < 240) { g = x; b = c; }
  else if (hue < 300) { r = x; b = c; }
  else { r = c; b = x; }
  const toHex = (n: number) => Math.round((n + m) * 255).toString(16).padStart(2, '0');
  return `#${toHex(r)}${toHex(g)}${toHex(b)}`;
}

export function rgbIntToHex(rgb: number): string {
  return '#' + (rgb & 0xffffff).toString(16).padStart(6, '0');
}

export function sanitizeStorageKey(raw: string): string {
  const cleaned = raw.trim().replace(/[:/\\]/g, '_').replace(/[^a-zA-Z0-9._-]/g, '_');
  return cleaned || 'default';
}
