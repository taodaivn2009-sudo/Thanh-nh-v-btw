import React, { useEffect, useState } from 'react';
import { Eye, EyeOff, Trash2, X } from 'lucide-react';
import {
  WAYPOINT_COLORS,
  WAYPOINT_ICONS,
  rgbIntToHex,
  type DimensionId,
  type SimWaypoint,
  type WaypointIconId,
} from '../lib/locatorMath';

interface WaypointManagerModalProps {
  open: boolean;
  dimension: DimensionId;
  waypoints: SimWaypoint[];
  onClose: () => void;
  onAddWaypoint: (name: string, iconType: WaypointIconId, colorRGB: number) => void;
  onToggleVisibility: (id: string) => void;
  onDeleteWaypoint: (id: string) => void;
}

const ITEMS_PER_PAGE = 6;

const DIMENSION_LABELS: Record<DimensionId, string> = {
  0: 'Thế Giới Chính (Overworld)',
  [-1]: 'Địa Ngục (The Nether)',
  1: 'The End',
};

export function WaypointManagerModal({
  open,
  dimension,
  waypoints,
  onClose,
  onAddWaypoint,
  onToggleVisibility,
  onDeleteWaypoint,
}: WaypointManagerModalProps) {
  const dimWaypoints = waypoints.filter((w) => w.dimension === dimension);
  const [nameInput, setNameInput] = useState('');
  const [iconIndex, setIconIndex] = useState(0);
  const [colorIndex, setColorIndex] = useState(1);
  const [page, setPage] = useState(0);

  const defaultSuggestedName =
    dimWaypoints.length === 0 ? 'Nhà' : `Điểm #${dimWaypoints.length + 1}`;

  useEffect(() => {
    if (open) {
      setNameInput(dimWaypoints.length === 0 ? 'Nhà' : `Điểm #${dimWaypoints.length + 1}`);
      setPage(0);
    }
  }, [open, dimension]);

  const totalPages = Math.max(1, Math.ceil(dimWaypoints.length / ITEMS_PER_PAGE));
  const safePage = Math.min(page, totalPages - 1);
  const visibleRows = dimWaypoints.slice(
    safePage * ITEMS_PER_PAGE,
    safePage * ITEMS_PER_PAGE + ITEMS_PER_PAGE
  );

  if (!open) return null;

  const selectedIcon = WAYPOINT_ICONS[iconIndex];
  const selectedColor = WAYPOINT_COLORS[colorIndex];

  const handleSave = (e: React.FormEvent) => {
    e.preventDefault();
    const finalName = nameInput.trim() || defaultSuggestedName;
    onAddWaypoint(finalName, selectedIcon.id, selectedColor.rgb);
    setNameInput(`Điểm #${dimWaypoints.length + 2}`);
    setPage(Math.max(0, Math.ceil((dimWaypoints.length + 1) / ITEMS_PER_PAGE) - 1));
  };

  return (
    <div
      className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 p-4"
      role="dialog"
      aria-modal="true"
      aria-labelledby="wp-manager-title"
    >
      <div className="w-full max-w-xl border border-slate-700 bg-slate-900 shadow-2xl">
        {/* Header */}
        <div className="flex items-center justify-between border-b border-slate-800 px-5 py-3.5">
          <div>
            <h2 id="wp-manager-title" className="text-base font-semibold text-slate-100">
              Điểm Định Vị Cá Nhân
            </h2>
            <p className="text-xs text-slate-400">
              {DIMENSION_LABELS[dimension]} · Ẩn tọa độ thô chuẩn BTW
            </p>
          </div>
          <button
            type="button"
            onClick={onClose}
            aria-label="Đóng quản lý điểm định vị"
            className="flex h-8 w-8 items-center justify-center text-slate-400 hover:bg-slate-800 hover:text-slate-100 transition-colors"
          >
            <X className="h-4 w-4" />
          </button>
        </div>

        {/* Quick-Save Section */}
        <form onSubmit={handleSave} className="border-b border-slate-800 bg-slate-950/50 p-5 space-y-3">
          <div className="flex items-center justify-between">
            <label htmlFor="wp-name-input" className="text-xs font-medium text-slate-300">
              Tên điểm định vị (lưu vị trí hiện tại)
            </label>
            <div className="flex items-center gap-2 text-xs text-slate-400">
              <span>Xem trước</span>
              <span
                className="inline-flex h-6 w-6 items-center justify-center border border-black bg-slate-800"
                style={{ backgroundColor: '#1e293b' }}
              >
                <span
                  className="block h-4 w-4"
                  style={{
                    backgroundColor: selectedColor.hex,
                    WebkitMaskImage: `url(${selectedIcon.texture})`,
                    maskImage: `url(${selectedIcon.texture})`,
                    WebkitMaskSize: 'contain',
                    maskSize: 'contain',
                    WebkitMaskRepeat: 'no-repeat',
                    maskRepeat: 'no-repeat',
                    WebkitMaskPosition: 'center',
                    maskPosition: 'center',
                  }}
                />
              </span>
            </div>
          </div>

          <input
            id="wp-name-input"
            type="text"
            maxLength={32}
            value={nameInput}
            onChange={(e) => setNameInput(e.target.value)}
            placeholder={defaultSuggestedName}
            className="w-full border border-slate-700 bg-slate-950 px-3 py-2 text-sm text-slate-100 placeholder:text-slate-500 focus:border-amber-500 focus:outline-none"
          />

          <div className="grid grid-cols-1 gap-2 sm:grid-cols-3">
            <button
              type="button"
              onClick={() => setIconIndex((prev) => (prev + 1) % WAYPOINT_ICONS.length)}
              className="border border-slate-700 bg-slate-800 px-3 py-2 text-xs font-medium text-slate-200 hover:bg-slate-700 transition-colors whitespace-nowrap"
            >
              Biểu tượng: {selectedIcon.label.split(' ')[0]}
            </button>

            <button
              type="button"
              onClick={() => setColorIndex((prev) => (prev + 1) % WAYPOINT_COLORS.length)}
              className="flex items-center justify-center gap-2 border border-slate-700 bg-slate-800 px-3 py-2 text-xs font-medium text-slate-200 hover:bg-slate-700 transition-colors whitespace-nowrap"
            >
              <span
                className="h-3 w-3 shrink-0 border border-black"
                style={{ backgroundColor: selectedColor.hex }}
              />
              <span>Màu: {selectedColor.label.split(' / ')[0]}</span>
            </button>

            <button
              type="submit"
              className="bg-amber-500 px-3 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400 transition-colors whitespace-nowrap"
            >
              Lưu vị trí này
            </button>
          </div>
        </form>

        {/* Saved Waypoints List (Filtered by Dimension, ZERO raw X/Y/Z) */}
        <div className="p-5">
          {dimWaypoints.length === 0 ? (
            <div className="py-10 text-center text-sm text-slate-400">
              Chưa có điểm định vị nào trong chiều không gian này.
            </div>
          ) : (
            <ul className="divide-y divide-slate-800 border border-slate-800" data-testid="waypoint-list">
              {visibleRows.map((wp) => {
                const iconMeta = WAYPOINT_ICONS.find((i) => i.id === wp.iconType) ?? WAYPOINT_ICONS[0];
                const hex = rgbIntToHex(wp.colorRGB);
                return (
                  <li
                    key={wp.id}
                    className="flex items-center justify-between gap-3 bg-slate-900 px-3.5 py-2.5 hover:bg-slate-800/60"
                  >
                    <div className="flex min-w-0 items-center gap-3">
                      <span
                        className="inline-flex h-7 w-7 shrink-0 items-center justify-center border border-black bg-slate-950"
                        style={{ opacity: wp.visible ? 1 : 0.4 }}
                      >
                        <span
                          className="block h-4 w-4"
                          style={{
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
                      </span>
                      <div className="min-w-0">
                        <p
                          className={`truncate text-sm font-medium ${
                            wp.visible ? 'text-slate-100' : 'text-slate-500 line-through'
                          }`}
                        >
                          {wp.name}
                        </p>
                        <p className="text-xs text-slate-500">
                          {iconMeta.label} · {wp.visible ? 'Đang hiện' : 'Đang ẩn'}
                        </p>
                      </div>
                    </div>

                    <div className="flex shrink-0 items-center gap-1.5">
                      <button
                        type="button"
                        onClick={() => onToggleVisibility(wp.id)}
                        aria-label={`${wp.visible ? 'Ẩn' : 'Hiện'} điểm ${wp.name}`}
                        className="inline-flex items-center gap-1 border border-slate-700 bg-slate-800 px-2.5 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-700 transition-colors whitespace-nowrap"
                      >
                        {wp.visible ? <EyeOff className="h-3.5 w-3.5" /> : <Eye className="h-3.5 w-3.5" />}
                        <span>{wp.visible ? 'Ẩn' : 'Hiện'}</span>
                      </button>
                      <button
                        type="button"
                        onClick={() => onDeleteWaypoint(wp.id)}
                        aria-label={`Xóa điểm ${wp.name}`}
                        className="inline-flex items-center gap-1 border border-rose-900/60 bg-rose-950/40 px-2.5 py-1.5 text-xs font-medium text-rose-300 hover:bg-rose-900/50 transition-colors whitespace-nowrap"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                        <span>Xóa</span>
                      </button>
                    </div>
                  </li>
                );
              })}
            </ul>
          )}

          {/* Pagination & Footer */}
          <div className="mt-4 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <button
                type="button"
                disabled={safePage <= 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-700 disabled:opacity-40 disabled:cursor-not-allowed whitespace-nowrap"
              >
                Trang trước
              </button>
              <span className="font-mono text-xs tabular-nums text-slate-400">
                Trang {safePage + 1} / {totalPages}
              </span>
              <button
                type="button"
                disabled={safePage >= totalPages - 1}
                onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
                className="border border-slate-700 bg-slate-800 px-3 py-1.5 text-xs font-medium text-slate-200 hover:bg-slate-700 disabled:opacity-40 disabled:cursor-not-allowed whitespace-nowrap"
              >
                Trang sau
              </button>
            </div>

            <button
              type="button"
              onClick={onClose}
              className="border border-slate-700 bg-slate-800 px-4 py-1.5 text-xs font-medium text-slate-100 hover:bg-slate-700 whitespace-nowrap"
            >
              Đóng (ESC)
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}
