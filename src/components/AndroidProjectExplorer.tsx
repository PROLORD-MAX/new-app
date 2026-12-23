import React, { useMemo, useState } from 'react';
import { Check, Copy, Download, FileCode2, FolderOpen, Search } from 'lucide-react';
import { ANDROID_PROJECT_FILES, CATEGORY_ORDER } from '../data/androidFiles';
import { Translations } from '../i18n/translations';

interface AndroidProjectExplorerProps {
  t: Translations;
  onDownloadZip: () => void;
}

export const AndroidProjectExplorer: React.FC<AndroidProjectExplorerProps> = ({
  t,
  onDownloadZip,
}) => {
  const [selectedPath, setSelectedPath] = useState<string>(
    ANDROID_PROJECT_FILES.find((f) => f.path.endsWith('ZltS50TozedDriver.kt'))?.path ??
      ANDROID_PROJECT_FILES[0]?.path ??
      ''
  );
  const [query, setQuery] = useState('');
  const [copied, setCopied] = useState(false);

  const filteredFiles = useMemo(() => {
    if (!query.trim()) return ANDROID_PROJECT_FILES;
    const q = query.trim().toLowerCase();
    return ANDROID_PROJECT_FILES.filter(
      (f) => f.path.toLowerCase().includes(q) || f.category.toLowerCase().includes(q)
    );
  }, [query]);

  const activeFile =
    ANDROID_PROJECT_FILES.find((f) => f.path === selectedPath) ?? ANDROID_PROJECT_FILES[0];

  const handleCopy = () => {
    if (!activeFile) return;
    navigator.clipboard?.writeText(activeFile.content);
    setCopied(true);
    setTimeout(() => setCopied(false), 1800);
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-4">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold text-slate-900 dark:text-slate-100">
            {t.explorerTitle}
          </h1>
          <p className="text-sm text-slate-600 dark:text-slate-400">
            {t.explorerSubtitle} · {ANDROID_PROJECT_FILES.length} {t.filesCount}
          </p>
        </div>

        <button
          type="button"
          onClick={onDownloadZip}
          className="px-4 py-2.5 rounded-xl bg-teal-700 hover:bg-teal-800 dark:bg-teal-500 dark:hover:bg-teal-400 text-white dark:text-slate-950 text-xs font-semibold inline-flex items-center gap-2 transition-colors whitespace-nowrap shrink-0 self-start sm:self-auto"
        >
          <Download className="w-4 h-4" />
          <span>{t.downloadZip}</span>
        </button>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 border border-slate-200 dark:border-slate-800 rounded-2xl overflow-hidden bg-white dark:bg-slate-900">
        {/* File Tree Sidebar */}
        <aside className="lg:col-span-4 border-b lg:border-b-0 lg:border-e border-slate-200 dark:border-slate-800 flex flex-col max-h-[680px]">
          <div className="p-3 border-b border-slate-200 dark:border-slate-800">
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute top-1/2 -translate-y-1/2 start-3" />
              <input
                type="text"
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder="Filter Kotlin / XML / Gradle..."
                className="w-full h-9 ps-9 pe-3 rounded-lg border border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950 text-xs text-slate-900 dark:text-slate-100 focus:outline-none focus:ring-2 focus:ring-teal-500"
              />
            </div>
          </div>

          <div className="flex-1 overflow-y-auto p-3 space-y-4" dir="ltr">
            {CATEGORY_ORDER.map((category) => {
              const items = filteredFiles.filter((f) => f.category === category);
              if (items.length === 0) return null;
              return (
                <div key={category} className="space-y-1">
                  <div className="flex items-center gap-1.5 px-2 text-[11px] font-semibold text-slate-500 dark:text-slate-400">
                    <FolderOpen className="w-3.5 h-3.5" />
                    <span>{category}</span>
                  </div>
                  <div className="space-y-0.5">
                    {items.map((file) => {
                      const active = file.path === activeFile?.path;
                      return (
                        <button
                          key={file.path}
                          type="button"
                          onClick={() => setSelectedPath(file.path)}
                          className={`w-full text-left px-2.5 py-2 rounded-lg text-xs font-mono flex items-center gap-2 transition-colors ${
                            active
                              ? 'bg-teal-50 dark:bg-teal-950/60 text-teal-800 dark:text-teal-300 font-semibold'
                              : 'text-slate-700 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800/70'
                          }`}
                        >
                          <FileCode2 className="w-3.5 h-3.5 shrink-0 opacity-70" />
                          <span className="truncate">{file.name}</span>
                        </button>
                      );
                    })}
                  </div>
                </div>
              );
            })}
          </div>
        </aside>

        {/* Source Code Viewer */}
        <div className="lg:col-span-8 flex flex-col max-h-[680px]" dir="ltr">
          {activeFile && (
            <>
              <div className="flex items-center justify-between gap-4 px-4 py-3 border-b border-slate-200 dark:border-slate-800 bg-slate-50 dark:bg-slate-950">
                <div className="font-mono text-xs text-slate-700 dark:text-slate-300 truncate">
                  android-project/{activeFile.path}
                </div>
                <button
                  type="button"
                  onClick={handleCopy}
                  className="px-3 py-1.5 rounded-lg border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 hover:bg-slate-100 dark:hover:bg-slate-800 text-xs font-medium text-slate-700 dark:text-slate-200 inline-flex items-center gap-1.5 whitespace-nowrap shrink-0"
                >
                  {copied ? <Check className="w-3.5 h-3.5 text-emerald-600" /> : <Copy className="w-3.5 h-3.5" />}
                  <span>{copied ? t.copiedLabel : t.copyFileBtn}</span>
                </button>
              </div>
              <div className="flex-1 overflow-auto bg-slate-950 text-slate-100 p-4">
                <pre className="text-xs leading-6 font-mono whitespace-pre">
                  <code>{activeFile.content}</code>
                </pre>
              </div>
            </>
          )}
        </div>
      </div>
    </div>
  );
};
