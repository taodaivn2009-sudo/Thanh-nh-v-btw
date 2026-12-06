import express from 'express';
import fs from 'fs';
import path from 'path';
import zlib from 'zlib';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const ROOT_DIR = __dirname;

const MOD_ROOT_FILES = [
  'settings.gradle',
  'build.gradle',
  'gradle.properties',
  'gradlew',
  'gradlew.bat',
  'LICENSE',
  'README.md',
  '.github/workflows/build-release.yml',
  'gradle/wrapper/gradle-wrapper.properties',
  'gradle/wrapper/gradle-wrapper.jar',
];

const MOD_DIRS = ['btw-locator-server', 'btw-locator-client'];

const TEXTURE_DIR = path.join(
  ROOT_DIR,
  'btw-locator-client',
  'src',
  'main',
  'resources',
  'assets',
  'btwlocator',
  'textures',
  'gui'
);

interface ProjectFileEntry {
  path: string;
  module: 'root' | 'server' | 'client' | 'ci';
  size: number;
  binary: boolean;
}

function walkDir(dirAbs: string, relPrefix: string, out: string[]): void {
  if (!fs.existsSync(dirAbs)) return;
  const entries = fs.readdirSync(dirAbs, { withFileTypes: true });
  entries.sort((a, b) => a.name.localeCompare(b.name));
  for (const entry of entries) {
    if (entry.name === 'build' || entry.name === '.gradle') continue;
    const abs = path.join(dirAbs, entry.name);
    const rel = relPrefix ? `${relPrefix}/${entry.name}` : entry.name;
    if (entry.isDirectory()) {
      walkDir(abs, rel, out);
    } else if (entry.isFile()) {
      out.push(rel);
    }
  }
}

function collectModFilePaths(): string[] {
  const files: string[] = [];
  for (const f of MOD_ROOT_FILES) {
    if (fs.existsSync(path.join(ROOT_DIR, f))) {
      files.push(f);
    }
  }
  for (const dir of MOD_DIRS) {
    walkDir(path.join(ROOT_DIR, dir), dir, files);
  }
  return files;
}

function classifyModule(relPath: string): ProjectFileEntry['module'] {
  if (relPath.startsWith('btw-locator-server/')) return 'server';
  if (relPath.startsWith('btw-locator-client/')) return 'client';
  if (relPath.startsWith('.github/')) return 'ci';
  return 'root';
}

function isBinaryFile(relPath: string): boolean {
  return /\.(png|jar|ico|zip)$/i.test(relPath);
}

// Pure-Node ZIP archive builder (STORE/DEFLATE with standard CRC32) for zero-dependency download
const CRC_TABLE = new Uint32Array(256);
for (let i = 0; i < 256; i++) {
  let c = i;
  for (let k = 0; k < 8; k++) {
    c = (c & 1) !== 0 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  }
  CRC_TABLE[i] = c >>> 0;
}

function crc32(buf: Buffer): number {
  let crc = 0xffffffff;
  for (let i = 0; i < buf.length; i++) {
    crc = CRC_TABLE[(crc ^ buf[i]) & 0xff] ^ (crc >>> 8);
  }
  return (crc ^ 0xffffffff) >>> 0;
}

function buildZipBuffer(relPaths: string[]): Buffer {
  const localChunks: Buffer[] = [];
  const centralChunks: Buffer[] = [];
  let offset = 0;

  for (const relPath of relPaths) {
    const absPath = path.join(ROOT_DIR, relPath);
    if (!fs.existsSync(absPath)) continue;
    const raw = fs.readFileSync(absPath);
    const compressed = zlib.deflateRawSync(raw, { level: 6 });
    const crc = crc32(raw);
    const nameBuf = Buffer.from(relPath, 'utf8');
    const isExec = relPath === 'gradlew';
    const externalAttr = isExec ? (0o100755 << 16) : (0o100644 << 16);

    const localHeader = Buffer.alloc(30);
    localHeader.writeUInt32LE(0x04034b50, 0);
    localHeader.writeUInt16LE(20, 4);
    localHeader.writeUInt16LE(0, 6);
    localHeader.writeUInt16LE(8, 8); // DEFLATE
    localHeader.writeUInt16LE(0, 10);
    localHeader.writeUInt16LE(0, 12);
    localHeader.writeUInt32LE(crc, 14);
    localHeader.writeUInt32LE(compressed.length, 18);
    localHeader.writeUInt32LE(raw.length, 22);
    localHeader.writeUInt16LE(nameBuf.length, 26);
    localHeader.writeUInt16LE(0, 28);

    localChunks.push(localHeader, nameBuf, compressed);

    const centralHeader = Buffer.alloc(46);
    centralHeader.writeUInt32LE(0x02014b50, 0);
    centralHeader.writeUInt16LE((3 << 8) | 20, 4); // Unix made-by for gradlew +x bit
    centralHeader.writeUInt16LE(20, 6);
    centralHeader.writeUInt16LE(0, 8);
    centralHeader.writeUInt16LE(8, 10);
    centralHeader.writeUInt16LE(0, 12);
    centralHeader.writeUInt16LE(0, 14);
    centralHeader.writeUInt32LE(crc, 16);
    centralHeader.writeUInt32LE(compressed.length, 20);
    centralHeader.writeUInt32LE(raw.length, 24);
    centralHeader.writeUInt16LE(nameBuf.length, 28);
    centralHeader.writeUInt16LE(0, 30);
    centralHeader.writeUInt16LE(0, 32);
    centralHeader.writeUInt16LE(0, 34);
    centralHeader.writeUInt16LE(0, 36);
    centralHeader.writeUInt32LE(externalAttr >>> 0, 38);
    centralHeader.writeUInt32LE(offset, 42);

    centralChunks.push(centralHeader, nameBuf);
    offset += localHeader.length + nameBuf.length + compressed.length;
  }

  const centralDir = Buffer.concat(centralChunks);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(0, 4);
  eocd.writeUInt16LE(0, 6);
  eocd.writeUInt16LE(centralChunks.length / 2, 8);
  eocd.writeUInt16LE(centralChunks.length / 2, 10);
  eocd.writeUInt32LE(centralDir.length, 12);
  eocd.writeUInt32LE(offset, 16);
  eocd.writeUInt16LE(0, 20);

  return Buffer.concat([...localChunks, centralDir, eocd]);
}

async function startServer() {
  const app = express();

  app.get('/api/project-files', (_req, res) => {
    const paths = collectModFilePaths();
    const files: ProjectFileEntry[] = paths.map((p) => {
      const stat = fs.statSync(path.join(ROOT_DIR, p));
      return {
        path: p,
        module: classifyModule(p),
        size: stat.size,
        binary: isBinaryFile(p),
      };
    });
    res.json({ files });
  });

  app.get('/api/file-content', (req, res) => {
    const requested = typeof req.query.path === 'string' ? req.query.path : '';
    const allowed = new Set(collectModFilePaths());
    if (!requested || !allowed.has(requested)) {
      res.status(404).json({ error: 'File not found in mod workspace' });
      return;
    }
    const abs = path.join(ROOT_DIR, requested);
    if (isBinaryFile(requested)) {
      const stat = fs.statSync(abs);
      res.json({
        path: requested,
        binary: true,
        size: stat.size,
        content: null,
      });
      return;
    }
    const content = fs.readFileSync(abs, 'utf8');
    res.json({
      path: requested,
      binary: false,
      size: Buffer.byteLength(content, 'utf8'),
      content,
    });
  });

  app.get('/api/texture/:name', (req, res) => {
    const rawName = path.basename(req.params.name);
    if (!/^[a-z0-9_]+\.png$/.test(rawName)) {
      res.status(400).send('Invalid texture name');
      return;
    }
    const filePath = path.join(TEXTURE_DIR, rawName);
    if (!fs.existsSync(filePath)) {
      res.status(404).send('Texture not found');
      return;
    }
    res.type('image/png').sendFile(filePath);
  });

  app.get('/api/download-zip', (_req, res) => {
    const paths = collectModFilePaths();
    const zipBuffer = buildZipBuffer(paths);
    res.setHeader('Content-Type', 'application/zip');
    res.setHeader('Content-Disposition', 'attachment; filename="btw-locator-bar-mc1.6.4.zip"');
    res.send(zipBuffer);
  });

  if (process.env.NODE_ENV !== 'production') {
    const { createServer: createViteServer } = await import('vite');
    const vite = await createViteServer({
      server: { middlewareMode: true },
      appType: 'spa',
    });
    app.use(vite.middlewares);
  } else {
    const distDir = path.join(ROOT_DIR, 'dist');
    app.use(express.static(distDir));
    app.get('*', (_req, res) => {
      res.sendFile(path.join(distDir, 'index.html'));
    });
  }

  const PORT = 3000;
  app.listen(PORT, '0.0.0.0', () => {
    console.log(`BTW Locator Bar Studio running on http://localhost:${PORT}`);
  });
}

startServer();
