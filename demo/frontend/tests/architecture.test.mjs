import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
const root = path.resolve(import.meta.dirname, '../src');
const files = fs.readdirSync(root, {recursive:true}).filter(f => /\.tsx?$/.test(f));
test('shared modules do not import application or feature implementations', () => {
  for (const file of files.filter(f => f.startsWith('shared'+path.sep) || f.startsWith('shared/'))) {
    const source = fs.readFileSync(path.join(root,file),'utf8');
    for (const match of source.matchAll(/from\s+['"]([^'"]+)['"]/g)) {
      if (!match[1].startsWith('.')) continue;
      const target = path.relative(root, path.resolve(root, path.dirname(file),match[1]));
      assert.ok(!/^(app|features)[/\\]/.test(target), file+' imports '+target);
    }
  }
});
test('feature modules do not import other feature implementations', () => {
  for (const file of files.filter(f => /^features[/\\]/.test(f))) {
    const feature = file.split(/[/\\]/)[1];
    for (const match of fs.readFileSync(path.join(root,file),'utf8').matchAll(/from\s+['"]([^'"]+)['"]/g)) {
      if (!match[1].startsWith('.')) continue;
      const target = path.relative(root, path.resolve(root,path.dirname(file),match[1])).split(/[/\\]/);
      assert.ok(target[0] !== 'app' && (target[0] !== 'features' || target[1] === feature), file+' imports '+match[1]);
    }
  }
});
