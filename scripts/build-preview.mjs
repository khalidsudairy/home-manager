// Turns the web export (dist/) into one self-contained HTML page with the JavaScript inlined.
// Usage: npx expo export -p web && node scripts/build-preview.mjs <out-dir>
// Writes <out-dir>/home-manager-preview.html (for embedding in a host page that supplies <html>/<head>)
// and <out-dir>/index.html (a complete standalone page for local testing).
import fs from 'node:fs';
import path from 'node:path';

const outDir = process.argv[2] ?? 'preview';
const dist = 'dist';
const html = fs.readFileSync(path.join(dist, 'index.html'), 'utf8');
const srcs = [...html.matchAll(/<script src="([^"]+)"[^>]*><\/script>/g)].map((m) => m[1]);
if (srcs.length === 0) throw new Error('No scripts found in dist/index.html');
const js = srcs
  .map((src) => fs.readFileSync(path.join(dist, src.replace(/^\//, '')), 'utf8'))
  .join('\n;\n')
  .replace(/<\/script/gi, '<\\/script');

const style = `<style>
html, body { height: 100%; }
html { box-sizing: border-box; }
body { margin: 0; overflow: hidden; background: #FFFFFF; }
@media (prefers-color-scheme: dark) { :root:not([data-theme="light"]) body { background: #121212; } }
:root[data-theme="dark"] body { background: #121212; }
#root { display: flex; height: 100%; flex: 1; }
</style>`;

const content = `<title>Home Manager</title>
${style}
<div id="root"></div>
<script>window.__EMBEDDED_PREVIEW__ = true;</script>
<script>${js}</script>
`;

fs.mkdirSync(outDir, { recursive: true });
fs.writeFileSync(path.join(outDir, 'home-manager-preview.html'), content);
fs.writeFileSync(
  path.join(outDir, 'index.html'),
  `<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
${content.replace('<script>window.__EMBEDDED_PREVIEW__ = true;</script>\n', '')}
</head>
<body></body>
</html>
`,
);
console.log(`Wrote ${outDir}/home-manager-preview.html (${Math.round(content.length / 1024)} KB)`);
