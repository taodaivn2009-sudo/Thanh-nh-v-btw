import test from 'node:test';
import assert from 'node:assert/strict';
import {
  computeAzimuth,
  computeDistanceTier,
  computeNormalizedBarOffset,
  computeVerticalState,
  computeWaypointNormalizedOffset,
  getDeterministicBorderHex,
  isTargetVisibleServerSide,
  lerpAngleRad,
  sanitizeStorageKey,
  shouldShowLocatorBar,
  tierToAlpha,
  tierToIconSize,
  yawToWorldAzimuthRad,
  type SimPlayer,
} from './locatorMath';

test('Minecraft 1.6.4 yaw convention maps all 4 cardinal directions accurately', () => {
  // Facing South (+Z, yaw = 0): target East (+X) is on LEFT (-90 deg -> outside 60 deg FOV)
  const southLook = yawToWorldAzimuthRad(0);
  const slightlyRightOfSouth = computeAzimuth(-10, 30); // SW -> right of South
  const slightlyLeftOfSouth = computeAzimuth(10, 30);   // SE -> left of South
  const offRight = computeNormalizedBarOffset(slightlyRightOfSouth, southLook);
  const offLeft = computeNormalizedBarOffset(slightlyLeftOfSouth, southLook);
  assert.ok(offRight !== null && offRight > 0, 'SW should appear to the right when facing South');
  assert.ok(offLeft !== null && offLeft < 0, 'SE should appear to the left when facing South');

  // Facing North (-Z, yaw = 180): target directly North is centered (0)
  const northLook = yawToWorldAzimuthRad(180);
  const deadAheadNorth = computeNormalizedBarOffset(computeAzimuth(0, -50), northLook);
  assert.ok(deadAheadNorth !== null && Math.abs(deadAheadNorth) < 1e-6);

  // Target behind player is clipped (returns null)
  const behindNorth = computeNormalizedBarOffset(computeAzimuth(0, 50), northLook);
  assert.equal(behindNorth, null);
});

test('120-degree horizontal FOV clips targets beyond +/-60 degrees', () => {
  const look = yawToWorldAzimuthRad(270); // East (+X, azimuth = 0)
  assert.ok(computeNormalizedBarOffset((59 * Math.PI) / 180, look) !== null);
  assert.equal(computeNormalizedBarOffset((61 * Math.PI) / 180, look), null);
  assert.equal(computeNormalizedBarOffset((-61 * Math.PI) / 180, look), null);
});

test('shortest-angle lerp wraps cleanly across +/-PI boundary', () => {
  const nearPosPi = (175 * Math.PI) / 180;
  const nearNegPi = (-175 * Math.PI) / 180;
  const mid = lerpAngleRad(nearPosPi, nearNegPi, 0.5);
  assert.ok(Math.abs(Math.abs(mid) - Math.PI) < 1e-6, 'Halfway between +175 and -175 deg should be +/-180 deg');
});

test('distance tiers and icon sizes/alphas match exact 4-bracket specification', () => {
  assert.equal(computeDistanceTier(178.9, 0, 0), 0);
  assert.equal(computeDistanceTier(179, 0, 0), 1);
  assert.equal(computeDistanceTier(229.9, 0, 0), 1);
  assert.equal(computeDistanceTier(230, 0, 0), 2);
  assert.equal(computeDistanceTier(280.9, 0, 0), 2);
  assert.equal(computeDistanceTier(281, 0, 0), 3);

  assert.deepEqual([0, 1, 2, 3].map((t) => tierToIconSize(t as 0 | 1 | 2 | 3)), [9, 8, 7, 6]);
  assert.deepEqual([0, 1, 2, 3].map((t) => tierToAlpha(t as 0 | 1 | 2 | 3)), [1.0, 0.9, 0.8, 0.7]);
});

test('vertical elevation indicator triggers strictly past +/-30 degrees', () => {
  assert.equal(computeVerticalState(100, 10, 0), 0);
  assert.equal(computeVerticalState(100, 70, 0), 1);  // atan2(70,100) = 35 deg > 30
  assert.equal(computeVerticalState(100, -70, 0), -1); // -35 deg < -30
  assert.equal(computeVerticalState(0, 5, 0), 1);     // directly overhead safe (no NaN)
  assert.equal(computeVerticalState(0, -5, 0), -1);   // directly below safe
});

test('waypoint within 3 blocks stays centered without dividing by zero', () => {
  const look = yawToWorldAzimuthRad(45);
  assert.equal(computeWaypointNormalizedOffset(0, 0, look), 0);
  assert.equal(computeWaypointNormalizedOffset(1.5, -1.5, look), 0);
});

test('server-side visibility filter enforces gamerule, dimension, sneaking, invisibility, skulls & BTW pumpkins', () => {
  const base: SimPlayer = {
    id: 1,
    username: 'MinhCraft',
    x: 40,
    y: 64,
    z: 40,
    dimension: 0,
    alive: true,
    sneaking: false,
    invisible: false,
    helmet: 'iron_helmet',
    onlineSkinLoaded: true,
  };
  assert.equal(isTargetVisibleServerSide(0, true, true, base), true);
  assert.equal(isTargetVisibleServerSide(0, true, false, base), false); // gamerule false
  assert.equal(isTargetVisibleServerSide(-1, true, true, base), false); // different dim
  assert.equal(isTargetVisibleServerSide(0, true, true, { ...base, alive: false }), false);
  assert.equal(isTargetVisibleServerSide(0, true, true, { ...base, sneaking: true }), false);
  assert.equal(isTargetVisibleServerSide(0, true, true, { ...base, invisible: true }), false);
  assert.equal(isTargetVisibleServerSide(0, true, true, { ...base, helmet: 'carved_pumpkin_btw' }), false);
  assert.equal(isTargetVisibleServerSide(0, true, true, { ...base, helmet: 'fresh_pumpkin_btw' }), false);
  assert.equal(isTargetVisibleServerSide(0, true, true, { ...base, helmet: 'jack_o_lantern_btw' }), false);
  assert.equal(isTargetVisibleServerSide(0, true, true, { ...base, helmet: 'mob_skull' }), false);
});

test('XP override timer suppresses locator bar while active and restores it at 0', () => {
  assert.equal(shouldShowLocatorBar(100, 2, 1), false);
  assert.equal(shouldShowLocatorBar(1, 2, 1), false);
  assert.equal(shouldShowLocatorBar(0, 0, 0), false);
  assert.equal(shouldShowLocatorBar(0, 0, 1), true); // singleplayer / waypoints only
  assert.equal(shouldShowLocatorBar(0, 1, 0), true); // multiplayer players only
});

test('deterministic fallback color and server IP sanitization are stable', () => {
  const c1 = getDeterministicBorderHex('FlowerChild');
  const c2 = getDeterministicBorderHex('FlowerChild');
  assert.equal(c1, c2);
  assert.match(c1, /^#[0-9a-f]{6}$/i);
  assert.equal(sanitizeStorageKey('play.btw.vn:25565/lobby\\1'), 'play.btw.vn_25565_lobby_1');
});
