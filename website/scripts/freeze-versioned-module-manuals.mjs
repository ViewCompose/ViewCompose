import {readFile, rm, writeFile} from 'node:fs/promises';
import {resolve} from 'node:path';
import {buildDir, collectFiles, relativeBuildPath} from './site-quality-lib.mjs';
import {loadDocumentationReleases} from './documentation-releases.mjs';

const repositoryRoot = resolve(import.meta.dirname, '..', '..');
export const staticManualMarker = 'data-viewcompose-static-release-manual';
const externalScriptPattern = /<script\b[^>]*\bsrc=(?:"[^"]*"|'[^']*'|[^\s>]+)[^>]*><\/script>/giu;

function manualPath(buildDirectory, locale, {artifact, version}) {
  return resolve(
    buildDirectory,
    ...(locale ? [locale] : []),
    'modules',
    artifact,
    version,
    'index.html',
  );
}

// Only frozen manuals have no hydration tree to reconcile. Use source offsets so removing a
// redundant wrapper cannot reserialize links, entities, whitespace or unrelated inline scripts.
async function compactStaticCode(source) {
  if (!source.includes('prism-code')) return source;
  // Source-only verification runs without the website's installed dependencies.
  const {load} = await import('cheerio');
  const $ = load(source, {sourceCodeLocationInfo: true});
  let output = '';
  let cursor = 0;
  for (const span of $('pre.prism-code > code > div.token-line > span.token')) {
    const attrs = span.attribs;
    const plain = attrs.class === 'token plain' && Object.keys(attrs).length === 1;
    const inherited = (attrs.class === 'token punctuation' || attrs.class === 'token operator') &&
      Object.keys(attrs).length === 2 && /^color:#[0-9a-f]{6}$/iu.test(attrs.style) &&
      attrs.style === span.parent.attribs.style;
    if ((!plain && !inherited) || span.children.some((node) => node.type !== 'text')) continue;
    const location = span.sourceCodeLocation;
    if (!location?.startTag || !location.endTag) continue;
    output += source.slice(cursor, location.startOffset);
    output += source.slice(location.startTag.endOffset, location.endTag.startOffset);
    cursor = location.endOffset;
  }
  return output + source.slice(cursor);
}

export async function freezeVersionedManualHtml(source) {
  const withoutHydration = source.replace(externalScriptPattern, '');
  if (withoutHydration.includes(`<html ${staticManualMarker}`)) return withoutHydration;
  const compacted = await compactStaticCode(withoutHydration);
  return compacted.replace('<html ', `<html ${staticManualMarker}=true `);
}

export async function freezeVersionedModuleManuals({
  buildDirectory = buildDir,
  root = repositoryRoot,
  locales = ['', 'zh-CN'],
  releaseLoader = loadDocumentationReleases,
} = {}) {
  const releases = await releaseLoader(root);
  let manualPages = 0;
  for (const locale of locales) {
    for (const entry of releases.entries) {
      const path = manualPath(buildDirectory, locale, entry);
      const source = await readFile(path, 'utf8');
      const frozen = await freezeVersionedManualHtml(source);
      if (frozen === source) {
        throw new Error(`Versioned module manual has no hydration payload to freeze: ${path}`);
      }
      await writeFile(path, frozen, 'utf8');
      manualPages += 1;
    }
  }

  const javascriptFiles = await collectFiles(
    buildDirectory,
    (path) => path.endsWith('.js') && relativeBuildPath(path).includes('assets/js/'),
  );
  const snapshotChunks = [];
  for (const path of javascriptFiles) {
    if ((await readFile(path, 'utf8')).includes(staticManualMarker)) snapshotChunks.push(path);
  }
  if (snapshotChunks.length !== manualPages) {
    throw new Error(
      `Expected one versioned-manual JavaScript chunk per static page: ` +
        `${snapshotChunks.length} chunks for ${manualPages} pages.`,
    );
  }
  await Promise.all(snapshotChunks.map((path) => rm(path)));
  console.log(
    `Versioned module manuals frozen as static HTML: ${manualPages} pages and ` +
      `${snapshotChunks.length} redundant hydration chunks removed.`,
  );
  return {manualPages, removedChunks: snapshotChunks.length};
}

