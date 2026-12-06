import React, { useState } from 'react';
import { Download } from 'lucide-react';
import { HudSimulator } from './components/HudSimulator';
import { ProjectExplorer } from './components/ProjectExplorer';
import { TexturesAndCiView } from './components/TexturesAndCiView';

type ActiveView = 'simulator' | 'explorer' | 'assets';

export default function App() {
  const [activeView, setActiveView] = useState<ActiveView>('simulator');

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex flex-col">
      {/* Strict 3-Zone Top Bar Contract */}
      <header className="sticky top-0 z-30 border-b border-slate-800 bg-slate-950/95 backdrop-blur-sm">
        <div className="mx-auto flex max-w-[1380px] items-center justify-between gap-8 px-6 py-3.5">
          {/* Zone 1: Single-line Brand Wordmark */}
          <span className="font-display text-base font-bold tracking-tight text-slate-100 whitespace-nowrap shrink-0">
            BTW Locator Bar
          </span>

          {/* Zone 2: Concise single-line navigation links */}
          <nav className="flex items-center gap-6 text-sm font-medium" aria-label="Primary">
            <button
              type="button"
              onClick={() => setActiveView('simulator')}
              className={`border-b-2 pb-0.5 transition-colors whitespace-nowrap shrink-0 ${
                activeView === 'simulator'
                  ? 'border-amber-500 text-slate-100'
                  : 'border-transparent text-slate-400 hover:text-slate-100'
              }`}
            >
              HUD Simulator
            </button>
            <button
              type="button"
              onClick={() => setActiveView('explorer')}
              className={`border-b-2 pb-0.5 transition-colors whitespace-nowrap shrink-0 ${
                activeView === 'explorer'
                  ? 'border-amber-500 text-slate-100'
                  : 'border-transparent text-slate-400 hover:text-slate-100'
              }`}
            >
              Project Files
            </button>
            <button
              type="button"
              onClick={() => setActiveView('assets')}
              className={`border-b-2 pb-0.5 transition-colors whitespace-nowrap shrink-0 ${
                activeView === 'assets'
                  ? 'border-amber-500 text-slate-100'
                  : 'border-transparent text-slate-400 hover:text-slate-100'
              }`}
            >
              Textures & CI
            </button>
          </nav>

          {/* Zone 3: Single Primary Action */}
          <div className="shrink-0">
            <a
              href="/api/download-zip"
              download="btw-locator-bar-mc1.6.4.zip"
              className="inline-flex items-center gap-2 bg-amber-500 px-4 py-2 text-xs font-semibold text-slate-950 hover:bg-amber-400 transition-colors whitespace-nowrap shrink-0"
            >
              <Download className="h-3.5 w-3.5" />
              <span>Tải Mod ZIP</span>
            </a>
          </div>
        </div>
      </header>

      {/* Main Workspace Container */}
      <main className="mx-auto w-full max-w-[1380px] flex-1 px-6 py-6">
        {activeView === 'simulator' && <HudSimulator />}
        {activeView === 'explorer' && <ProjectExplorer />}
        {activeView === 'assets' && <TexturesAndCiView />}
      </main>
    </div>
  );
}
