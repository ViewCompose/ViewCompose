import assert from 'node:assert/strict';
import {mkdir, mkdtemp, readFile, rm, writeFile} from 'node:fs/promises';
import {tmpdir} from 'node:os';
import {resolve} from 'node:path';
import test from 'node:test';
import {
  freezeVersionedManualHtml,
  freezeVersionedModuleManuals,
  staticManualMarker,
} from '../freeze-versioned-module-manuals.mjs';

test('versioned manuals become static HTML and discard only their hydration chunks', async () => {
  const root = await mkdtemp(resolve(tmpdir(), 'viewcompose-static-manual-test-'));
  const entry = {artifact: 'viewcompose-runtime', version: '1.0.0'};
  try {
    for (const locale of ['', 'zh-CN']) {
      const page = resolve(
        root,
        ...(locale ? [locale] : []),
        'modules/viewcompose-runtime/1.0.0/index.html',
      );
      const assets = resolve(root, ...(locale ? [locale] : []), 'assets/js');
      await mkdir(resolve(page, '..'), {recursive: true});
      await mkdir(assets, {recursive: true});
      await writeFile(
        page,
        '<html lang="en"><head><script>inline()</script><script src=/assets/js/main.js defer></script></head><body>Manual</body></html>',
        'utf8',
      );
      await writeFile(
        resolve(assets, `manual-${locale || 'en'}.js`),
        `const marker = '${staticManualMarker}';`,
        'utf8',
      );
      await writeFile(resolve(assets, `main-${locale || 'en'}.js`), 'main();', 'utf8');
    }

    const result = await freezeVersionedModuleManuals({
      buildDirectory: root,
      root: '/repository',
      releaseLoader: async () => ({entries: [entry]}),
    });

    assert.deepEqual(result, {manualPages: 2, removedChunks: 2});
    for (const locale of ['', 'zh-CN']) {
      const page = resolve(
        root,
        ...(locale ? [locale] : []),
        'modules/viewcompose-runtime/1.0.0/index.html',
      );
      const html = await readFile(page, 'utf8');
      assert.match(html, new RegExp(`<html ${staticManualMarker}=true`, 'u'));
      assert.match(html, /<script>inline\(\)<\/script>/u);
      assert.doesNotMatch(html, /<script\b[^>]*\bsrc=/u);
      assert.equal(
        await readFile(
          resolve(root, ...(locale ? [locale] : []), 'assets/js', `main-${locale || 'en'}.js`),
          'utf8',
        ),
        'main();',
      );
    }
  } finally {
    await rm(root, {recursive: true, force: true});
  }
});


test('static code keeps escaped text, line breaks, distinct styles and semantic markup', () => {
  const plain = '<span class="token plain">a &amp; b &lt; c</span>';
  const same = '<span class="token operator" style=color:#393A34> + </span>';
  const keep = [
    '<span class="token keyword" style=color:#00009f>val</span>',
    '<span class="token operator" style=color:#ffffff> - </span>',
    '<span class="token plain" style=display:inline-block> </span>',
    '<span class="token plain" id=anchor>value</span>',
    '<span class="token plain"><b>bold</b></span>',
    '<span class="token punctuation" style=color:#393A34;opacity:0.9>:</span>',
  ].join('');
  const block = '<pre class=prism-code><code><div class=token-line style=color:#393A34>';
  const example = block + plain + same + keep + '<br/></div></code></pre>';
  const source = '<html lang=en><body>' + plain + example + '<script>inline()</script></body></html>';
  const expected = source.replace('<html ', `<html ${staticManualMarker}=true `)
    .replace(block + plain + same, block + 'a &amp; b &lt; c + ');
  assert.equal(freezeVersionedManualHtml(source), expected);
  assert.equal(freezeVersionedManualHtml(expected), expected);
});

