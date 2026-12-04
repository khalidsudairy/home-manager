// Transpiles the web app's pure logic (src/lib, src/data/seed.ts, src/data/types.ts) to plain ES
// modules in a temp folder so generate.mjs can run it with Node. Used only to produce test
// expectations for the Android unit tests.
import fs from 'node:fs';
import path from 'node:path';
import { createRequire } from 'node:module';

const here = path.dirname(new URL(import.meta.url).pathname);
const root = path.resolve(here, '../../../..');
const require = createRequire(path.join(root, 'package.json'));
const ts = require('typescript');

export function transpileWebLogic(outDir) {
  fs.mkdirSync(outDir, { recursive: true });
  const files = {
    'lib/dates.ts': 'dates', 'lib/payroll.ts': 'payroll', 'lib/expenses.ts': 'expenses', 'lib/zatca.ts': 'zatca',
    'lib/match.ts': 'match', 'lib/assets.ts': 'assets', 'lib/staffExtras.ts': 'staffExtras', 'lib/nationalities.ts': 'nationalities',
    'data/seed.ts': 'seed', 'data/types.ts': 'types',
  };
  const byAlias = { '@/lib/dates': 'dates', '@/lib/payroll': 'payroll', '@/data/types': 'types', './dates': 'dates', './payroll': 'payroll', './types': 'types' };
  for (const [rel, name] of Object.entries(files)) {
    const src = fs.readFileSync(path.join(root, 'src', rel), 'utf8');
    let js = ts.transpileModule(src, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 } }).outputText;
    js = js.replace(/from ['"]([^'"]+)['"]/g, (m, spec) => (byAlias[spec] ? `from './${byAlias[spec]}.mjs'` : m));
    fs.writeFileSync(path.join(outDir, `${name}.mjs`), js);
  }
}
