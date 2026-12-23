import assert from 'node:assert/strict';
import test from 'node:test';
import {freezeVersionedManualHtml, staticManualMarker} from '../../freeze-versioned-module-manuals.mjs';

test('static code keeps escaped text, line breaks, distinct styles and semantic markup', async () => {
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
  assert.equal(await freezeVersionedManualHtml(source), expected);
  assert.equal(await freezeVersionedManualHtml(expected), expected);
});
