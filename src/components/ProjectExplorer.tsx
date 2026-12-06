import React, { useEffect, useMemo, useState } from 'react';
import { Check, Copy, FileCode2, FolderTree, Search } from 'lucide-react';

interface ProjectFileItem {
  path: string;
  module: 'root' | 'server' | 'client' | 'ci';
  size: number;
  binary: boolean;
}

type ModuleFilter = 'all' | 'server' | 'client' | 'root' | 'ci';

export function ProjectExplorer() {
  const [files, setFiles] = useState<ProjectFileItem[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [moduleFilter, setModuleFilter] = useState<ModuleFilter>('all');
  const [searchQuery, setSearchQuery] = useState('');
  const [selectedPath, setSelectedPath] = useState<string>('');
  const [fileContent, setFileContent] = useState<string | null>(null);
  const [fileIsBinary, setFileIsBinary] = useState(false);
  const [contentLoading, setContentLoading] = useState(false);
  const [copied, setCopied] = useState(false);

  useEffect(() => {
    let active = true;
    fetch('/api/project-files')
      .then((res) => {
        if (!res.ok) throw new Error('Không thể tải danh sách tệp dự án.');
        return res.json();
      })
      .then((data: { files: ProjectFileItem[] }) => {
        if (!active) return;
        setFiles(data.files);
        const defaultFile =
          data.files.find((f) => f.path.endsWith('PlayerVisibilityFilter.java')) ??
          data.files.find((f) => !f.binary) ??
          data.files[0];
        if (defaultFile) {
          setSelectedPath(defaultFile.path);
        }
        setLoading(false);
      })
      .catch((err: Error) => {
        if (!active) return;
        setError(err.message);
        setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (!selectedPath) return;
    let active = true;
    setContentLoading(true);
    setCopied(false);
    fetch(`/api/file-content?path=${encodeURIComponent(selectedPath)}`)
      .then((res) => res.json())
      .then((data: { binary: boolean; content: string | null }) => {
        if (!active) return;
        setFileIsBinary(data.binary);
        setFileContent(data.content);
        setContentLoading(false);
      })
      .catch(() => {
        if (!active) return;
        setFileContent(null);
        setContentLoading(false);
      });
    return () => {
      active = false;
    };
  }, [selectedPath]);

  const filteredFiles = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return files.filter((f) => {
      if (moduleFilter !== 'all' && f.module !== moduleFilter) return false;
      if (q && !f.path.toLowerCase().includes(q)) return false;
      return true;
    });
  }, [files, moduleFilter, searchQuery]);

  const handleCopy = () => {
    if (!fileContent) return;
    navigator.clipboard.writeText(fileContent).then(() => {
      setCopied(true);
      window.setTimeout(() => setCopied(false), 1800);
    });
  };

  if (loading) {
    return (
      <div className="border border-slate-800 bg-slate-900/80 p-8 text-sm text-slate-400">
        Đang đọc cây thư mục dự án Gradle...
      </div>
    );
  }

  if (error) {
    return (
      <div className="border border-rose-800 bg-rose-950/40 p-6 text-sm text-rose-300">
        {error}
      </div>
    );
  }

  const filterTabs: { id: ModuleFilter; label: string }[] = [
    { id: 'all', label: `Tất cả (${files.length})` },
    { id: 'server', label: 'btw-locator-server' },
    { id: 'client', label: 'btw-locator-client' },
    { id: 'root', label: 'Gradle / Wrapper' },
    { id: 'ci', label: 'GitHub Actions' },
  ];

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-12 items-stretch">
      {/* Left Sidebar: File Tree */}
      <aside className="lg:col-span-4 flex flex-col border border-slate-800 bg-slate-900/80">
        <div className="border-b border-slate-800 p-4 space-y-3">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <FolderTree className="h-4 w-4 text-amber-400" />
              <h2 className="text-sm font-semibold text-slate-100">Mã nguồn Multi-Module</h2>
            </div>
            <span className="font-mono text-xs tabular-nums text-slate-400">
              {filteredFiles.length} tệp
            </span>
          </div>

          <div className="relative">
            <Search className="pointer-events-none absolute left-2.5 top-2.5 h-3.5 w-3.5 text-slate-500" />
            <input
              type="text"
              value={searchQuery}
              onChange={(e) => setSearchQuery(e.target.value)}
              placeholder="Tìm file (vd: Mixin, build.gradle)..."
              aria-label="Tìm tệp dự án"
              className="w-full border border-slate-700 bg-slate-950 py-1.5 pl-8 pr-3 text-xs text-slate-100 placeholder:text-slate-500 focus:border-amber-500 focus:outline-none"
            />
          </div>

          <div className="flex flex-wrap gap-1">
            {filterTabs.map((tab) => (
              <button
                key={tab.id}
                type="button"
                onClick={() => setModuleFilter(tab.id)}
                className={`px-2 py-1 text-xs font-medium transition-colors whitespace-nowrap ${
                  moduleFilter === tab.id
                    ? 'bg-amber-500 text-slate-950'
                    : 'bg-slate-800 text-slate-300 hover:bg-slate-700'
                }`}
              >
                {tab.label}
              </button>
            ))}
          </div>
        </div>

        <ul className="max-h-[560px] flex-1 divide-y divide-slate-800/60 overflow-y-auto">
          {filteredFiles.map((file) => {
            const active = file.path === selectedPath;
            const lastSlash = file.path.lastIndexOf('/');
            const fileName = lastSlash >= 0 ? file.path.slice(lastSlash + 1) : file.path;
            const dirPath = lastSlash >= 0 ? file.path.slice(0, lastSlash) : 'root';
            return (
              <li key={file.path}>
                <button
                  type="button"
                  onClick={() => setSelectedPath(file.path)}
                  className={`flex w-full items-center justify-between gap-2 px-3.5 py-2 text-left transition-colors ${
                    active
                      ? 'bg-slate-800 text-amber-300'
                      : 'text-slate-200 hover:bg-slate-800/50'
                  }`}
                >
                  <div className="min-w-0">
                    <div className="truncate font-mono text-xs font-medium">{fileName}</div>
                    <div className="truncate font-mono text-[10px] text-slate-500">{dirPath}</div>
                  </div>
                  <span className="shrink-0 font-mono text-[11px] tabular-nums text-slate-500">
                    {file.size >= 1024 ? `${(file.size / 1024).toFixed(1)}KB` : `${file.size}B`}
                  </span>
                </button>
              </li>
            );
          })}
          {filteredFiles.length === 0 && (
            <li className="p-6 text-center text-xs text-slate-500">
              Không tìm thấy tệp phù hợp.
            </li>
          )}
        </ul>
      </aside>

      {/* Right Pane: Code Viewer */}
      <section className="lg:col-span-8 flex flex-col border border-slate-800 bg-slate-900/80">
        <div className="flex items-center justify-between gap-3 border-b border-slate-800 px-4 py-3">
          <div className="flex min-w-0 items-center gap-2">
            <FileCode2 className="h-4 w-4 shrink-0 text-amber-400" />
            <span className="truncate font-mono text-xs font-medium text-slate-100">
              {selectedPath || 'Chọn một tệp'}
            </span>
          </div>
          {!fileIsBinary && fileContent !== null && (
            <button
              type="button"
              onClick={handleCopy}
              className="inline-flex shrink-0 items-center gap-1.5 border border-slate-700 bg-slate-800 px-3 py-1 text-xs font-medium text-slate-200 hover:bg-slate-700 transition-colors whitespace-nowrap"
            >
              {copied ? <Check className="h-3.5 w-3.5 text-emerald-400" /> : <Copy className="h-3.5 w-3.5" />}
              <span>{copied ? 'Đã sao chép' : 'Sao chép'}</span>
            </button>
          )}
        </div>

        <div className="flex-1 overflow-auto bg-[#090d14] p-4 max-h-[620px]">
          {contentLoading ? (
            <p className="font-mono text-xs text-slate-500">Đang tải nội dung tệp...</p>
          ) : fileIsBinary ? (
            <div className="space-y-3 py-8 text-center">
              <p className="text-sm text-slate-300">Tệp nhị phân ({selectedPath})</p>
              {selectedPath.endsWith('.png') && selectedPath.includes('textures/gui/') && (
                <img
                  src={`/api/texture/${selectedPath.split('/').pop()}`}
                  alt={selectedPath}
                  className="pixelated mx-auto border border-slate-700 bg-slate-900 p-4"
                  style={{ minWidth: 96, maxHeight: 160 }}
                />
              )}
            </div>
          ) : (
            <pre className="font-mono text-xs leading-relaxed text-slate-200 whitespace-pre">
              <code>{fileContent ?? ''}</code>
            </pre>
          )}
        </div>
      </section>
    </div>
  );
}
