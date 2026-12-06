import React from 'react';
import { GitBranch, Layers, Network } from 'lucide-react';

const TEXTURE_SPECS = [
  {
    file: 'locator_bar_bg.png',
    title: 'Nền thanh định vị',
    size: '182 × 5 px',
    usage: 'Vẽ tại y = height - 29 thay thế thanh XP khi có mục tiêu hoặc waypoint.',
    wide: true,
  },
  {
    file: 'steve_head.png',
    title: 'Đầu Steve dự phòng',
    size: '16 × 16 px',
    usage: 'Hiển thị kèm viền 1px màu định danh băm từ username khi offline/đang tải skin.',
    wide: false,
  },
  {
    file: 'arrow_up.png',
    title: 'Mũi tên lên',
    size: '5 × 3 px',
    usage: 'Vẽ ngay mép trên icon khi góc cao độ atan2(dy, horizDist) > +30°.',
    wide: false,
  },
  {
    file: 'arrow_down.png',
    title: 'Mũi tên xuống',
    size: '5 × 3 px',
    usage: 'Vẽ ngay mép dưới icon khi góc cao độ atan2(dy, horizDist) < -30°.',
    wide: false,
  },
  {
    file: 'waypoint_house.png',
    title: 'Icon Nhà (House)',
    size: '16 × 16 px',
    usage: 'Nền trong suốt nét trắng, nhuộm màu linh hoạt bằng GL11.glColor4f.',
    wide: false,
  },
  {
    file: 'waypoint_pickaxe.png',
    title: 'Icon Mỏ (Pickaxe)',
    size: '16 × 16 px',
    usage: 'Nền trong suốt nét trắng, đánh dấu hầm mỏ/tài nguyên cá nhân.',
    wide: false,
  },
  {
    file: 'waypoint_star.png',
    title: 'Icon Ngôi sao (Star)',
    size: '16 × 16 px',
    usage: 'Nền trong suốt nét trắng, đánh dấu cổng Nether hoặc công trình quan trọng.',
    wide: false,
  },
  {
    file: 'waypoint_flag.png',
    title: 'Icon Cờ (Flag)',
    size: '16 × 16 px',
    usage: 'Nền trong suốt nét trắng, đánh dấu điểm tập kết hoặc pháo đài.',
    wide: false,
  },
];

export function TexturesAndCiView() {
  return (
    <div className="space-y-6">
      {/* Real PNG Texture Gallery */}
      <section className="border border-slate-800 bg-slate-900/80 p-5">
        <div className="mb-4 flex items-center justify-between border-b border-slate-800 pb-3">
          <div className="flex items-center gap-2">
            <Layers className="h-4 w-4 text-amber-400" />
            <h2 className="text-sm font-semibold text-slate-100">
              Tài nguyên Texture PNG (assets/btwlocator/textures/gui/)
            </h2>
          </div>
          <span className="font-mono text-xs text-slate-400">8 tệp PNG chuẩn OpenGL 1.1</span>
        </div>

        <div className="space-y-4">
          {/* Row 1: Full-width Locator Bar Background (182x5) */}
          {TEXTURE_SPECS.slice(0, 1).map((tex) => (
            <div
              key={tex.file}
              className="flex flex-col gap-4 border border-slate-800 bg-slate-950/70 p-4 md:flex-row md:items-center md:justify-between"
            >
              <div className="flex h-20 flex-1 items-center justify-center border border-slate-800/80 bg-[radial-gradient(#1e293b_1px,transparent_1px)] [background-size:8px_8px] px-4">
                <img
                  src={`/api/texture/${tex.file}`}
                  alt={tex.title}
                  className="pixelated"
                  style={{ width: 546, height: 15, maxWidth: '100%' }}
                />
              </div>
              <div className="md:w-80 shrink-0">
                <div className="flex items-baseline justify-between gap-2">
                  <h3 className="text-xs font-semibold text-slate-100">{tex.title}</h3>
                  <span className="font-mono text-[11px] tabular-nums text-amber-400">{tex.size}</span>
                </div>
                <p className="mt-0.5 font-mono text-[11px] text-slate-500">{tex.file}</p>
                <p className="mt-1.5 text-xs text-slate-400 leading-relaxed">{tex.usage}</p>
              </div>
            </div>
          ))}

          {/* Row 2: 3 HUD Indicator Textures (Steve fallback, Arrow Up, Arrow Down) */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-3">
            {TEXTURE_SPECS.slice(1, 4).map((tex) => (
              <div
                key={tex.file}
                className="flex flex-col justify-between border border-slate-800 bg-slate-950/70 p-4"
              >
                <div className="mb-3 flex h-24 items-center justify-center border border-slate-800/80 bg-[radial-gradient(#1e293b_1px,transparent_1px)] [background-size:8px_8px] p-3">
                  <img
                    src={`/api/texture/${tex.file}`}
                    alt={tex.title}
                    className="pixelated"
                    style={tex.file.startsWith('arrow_') ? { width: 40, height: 24 } : { width: 56, height: 56 }}
                  />
                </div>
                <div>
                  <div className="flex items-baseline justify-between gap-2">
                    <h3 className="text-xs font-semibold text-slate-100">{tex.title}</h3>
                    <span className="font-mono text-[11px] tabular-nums text-amber-400">{tex.size}</span>
                  </div>
                  <p className="mt-0.5 font-mono text-[11px] text-slate-500">{tex.file}</p>
                  <p className="mt-1.5 text-xs text-slate-400 leading-relaxed">{tex.usage}</p>
                </div>
              </div>
            ))}
          </div>

          {/* Row 3: 4 Waypoint Icon Textures (House, Pickaxe, Star, Flag) */}
          <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
            {TEXTURE_SPECS.slice(4).map((tex) => (
              <div
                key={tex.file}
                className="flex flex-col justify-between border border-slate-800 bg-slate-950/70 p-4"
              >
                <div className="mb-3 flex h-24 items-center justify-center border border-slate-800/80 bg-[radial-gradient(#1e293b_1px,transparent_1px)] [background-size:8px_8px] p-3">
                  <img
                    src={`/api/texture/${tex.file}`}
                    alt={tex.title}
                    className="pixelated"
                    style={{ width: 56, height: 56 }}
                  />
                </div>
                <div>
                  <div className="flex items-baseline justify-between gap-2">
                    <h3 className="text-xs font-semibold text-slate-100">{tex.title}</h3>
                    <span className="font-mono text-[11px] tabular-nums text-amber-400">{tex.size}</span>
                  </div>
                  <p className="mt-0.5 font-mono text-[11px] text-slate-500">{tex.file}</p>
                  <p className="mt-1.5 text-xs text-slate-400 leading-relaxed">{tex.usage}</p>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      {/* Protocol & CI Specification */}
      <section className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="border border-slate-800 bg-slate-900/80 p-5">
          <div className="mb-4 flex items-center gap-2 border-b border-slate-800 pb-3">
            <Network className="h-4 w-4 text-amber-400" />
            <h2 className="text-sm font-semibold text-slate-100">
              Giao thức Opt-in Packet250CustomPayload
            </h2>
          </div>

          <table className="w-full text-left text-xs">
            <thead>
              <tr className="border-b border-slate-800 text-slate-400">
                <th className="py-2 pr-3 font-medium">Kênh (≤20 ký tự)</th>
                <th className="py-2 pr-3 font-medium">Chiều</th>
                <th className="py-2 font-medium">Cấu trúc Binary</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/70 font-mono">
              <tr>
                <td className="py-2.5 pr-3 text-amber-300">BTWLoc|Hello</td>
                <td className="py-2.5 pr-3 text-slate-300">C → S</td>
                <td className="py-2.5 text-slate-400">int protocolVersion (4B)</td>
              </tr>
              <tr>
                <td className="py-2.5 pr-3 text-amber-300">BTWLoc|Names</td>
                <td className="py-2.5 pr-3 text-slate-300">S → C</td>
                <td className="py-2.5 text-slate-400">short count + [short id, UTF username]</td>
              </tr>
              <tr>
                <td className="py-2.5 pr-3 text-amber-300">BTWLoc|Sync</td>
                <td className="py-2.5 pr-3 text-slate-300">S → C</td>
                <td className="py-2.5 text-slate-400">
                  short count + [short id, float azimuth, byte tier, byte vertical] (8B/mục tiêu)
                </td>
              </tr>
            </tbody>
          </table>
        </div>

        <div className="border border-slate-800 bg-slate-900/80 p-5">
          <div className="mb-4 flex items-center gap-2 border-b border-slate-800 pb-3">
            <GitBranch className="h-4 w-4 text-amber-400" />
            <h2 className="text-sm font-semibold text-slate-100">
              GitHub Actions Tự động Build & Release
            </h2>
          </div>

          <dl className="space-y-2.5 text-xs">
            <div className="flex justify-between gap-4 border-b border-slate-800/60 pb-2">
              <dt className="text-slate-400">Workflow file</dt>
              <dd className="font-mono text-slate-100">.github/workflows/build-release.yml</dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-800/60 pb-2">
              <dt className="text-slate-400">Trigger & Permissions</dt>
              <dd className="font-mono text-slate-100">push (main, master) · contents: write</dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-800/60 pb-2">
              <dt className="text-slate-400">Toolchain</dt>
              <dd className="font-mono text-slate-100">JDK 17 Temurin · Legacy Fabric Loom · BTW CE 3.1.1</dd>
            </div>
            <div className="flex justify-between gap-4 border-b border-slate-800/60 pb-2">
              <dt className="text-slate-400">Release Action</dt>
              <dd className="font-mono text-slate-100">softprops/action-gh-release@v2 · build-run_number</dd>
            </div>
            <div className="flex justify-between gap-4">
              <dt className="text-slate-400">2 tệp JAR độc lập</dt>
              <dd className="font-mono text-emerald-400 text-right">
                btw-locator-server-1.0.0.jar<br />btw-locator-client-1.0.0.jar
              </dd>
            </div>
          </dl>
        </div>
      </section>
    </div>
  );
}
