/*
 * Uploads the jars to CurseForge. Used by the "Publish to CurseForge" workflow.
 *
 *   node .github/scripts/publish-curseforge.mjs           checks everything that can go wrong before the jars are built
 *   node .github/scripts/publish-curseforge.mjs <folder>  uploads the jars in that folder
 *
 * What to upload comes from versions/*.properties, and the notes from CHANGELOG.md. The rest is in environment variables:
 *   CURSEFORGE_TOKEN, CURSEFORGE_PROJECT_ID
 *   MINECRAFT      a file in versions/, or all
 *   LOADER         fabric, forge, neoforge or all
 *   RELEASE_TYPE   release, beta or alpha
 *   DRY_RUN        true to only show what would be uploaded
 */
import { appendFileSync, readFileSync, readdirSync } from 'node:fs';
import { basename, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const API = process.env.CURSEFORGE_API ?? 'https://minecraft.curseforge.com/api';
const LOADERS = { fabric: 'Fabric', forge: 'Forge', neoforge: 'NeoForge' };
const { CURSEFORGE_TOKEN: token, CURSEFORGE_PROJECT_ID: project, GITHUB_STEP_SUMMARY: summary } = process.env;
const { MINECRAFT: onlyMinecraft = 'all', LOADER: onlyLoader = 'all', RELEASE_TYPE: releaseType = 'release' } = process.env;
const dryRun = process.env.DRY_RUN === 'true';
const folder = process.argv[2];
const root = fileURLToPath(new URL('../../', import.meta.url));

function fail(message) {
  console.error(`::error::${message}`);
  process.exit(1);
}

function properties(file) {
  return Object.fromEntries(readFileSync(join(root, file), 'utf8').split(/\r?\n/)
    .filter((line) => /^[\w.]+=/.test(line))
    .map((line) => [line.slice(0, line.indexOf('=')), line.slice(line.indexOf('=') + 1).trim()]));
}

async function request(path, options = {}) {
  const response = await fetch(API + path, { ...options, headers: { 'X-Api-Token': token } });
  const text = await response.text();
  if (!response.ok) throw new Error(`CurseForge answered ${response.status}: ${text.slice(0, 500)}`);
  return JSON.parse(text);
}

// ------------------------------------------------------------------------------------------------ What to upload

const mod = properties('gradle.properties');
const list = (value) => value.split(',').map((item) => item.trim());

// Oldest version of Minecraft first, so the newest ends up on top of the list on CurseForge
const uploads = readdirSync(join(root, 'versions')).map((file) => basename(file, '.properties'))
  .sort((a, b) => a.localeCompare(b, 'en', { numeric: true }))
  .filter((target) => onlyMinecraft === 'all' || onlyMinecraft === target)
  .flatMap((target) => {
    const settings = properties(`versions/${target}.properties`);
    const version = `${settings.version_prefix}.${mod.mod_revision}`;
    return Object.keys(LOADERS)
      .filter((loader) => settings[`${loader}_version`] && (onlyLoader === 'all' || onlyLoader === loader))
      .map((loader) => {
        const loaders = list(settings[`${loader}_publish_loaders`] ?? LOADERS[loader]);
        return {
          file: `${mod.mod_id}-${loader}-${settings.minecraft_label}-${version}.jar`,
          name: `${mod.mod_name} ${version} (${loaders.join('/')} ${settings.minecraft_label})`,
          minecraft: list(settings.publish_minecraft_versions),
          loaders,
          java: settings.java_version,
          needsFabricApi: loader === 'fabric',
        };
      });
  });
if (!uploads.length) {
  fail(onlyMinecraft === '1.20.1' && onlyLoader === 'neoforge' ? 'On 1.20.1, NeoForge uses the same file as Forge. Pick Forge instead.'
    : `There is nothing to upload for Minecraft "${onlyMinecraft}" and loader "${onlyLoader}".`);
}

const changelog = readFileSync(join(root, 'CHANGELOG.md'), 'utf8').split(/^## /m)
  .find((section) => section.split(/\r?\n/, 1)[0].trim() === `Release ${mod.mod_revision}`)?.replace(/^.*\r?\n/, '').trim();
if (!changelog) fail(`CHANGELOG.md has no "## Release ${mod.mod_revision}". Write down what is new there, it's shown with every file.`);

// ------------------------------------------------------------------------------------------ Is everything set up?

const settings = 'in the repository\'s settings, under "Secrets and variables" > "Actions"';
if (!token) fail(`Add a secret named CURSEFORGE_TOKEN ${settings}. You can make one at https://legacy.curseforge.com/account/api-tokens.`);
if (!/^\d+$/.test(project ?? '')) {
  const problem = `Add a variable named CURSEFORGE_PROJECT_ID ${settings}. It's the number under "About Project" on the mod's CurseForge page.`;
  if (!dryRun) fail(problem);
  console.log(`::warning::${problem}`);
}

// CurseForge wants the ids of versions. Names aren't enough: there is a 1.21.1 for Minecraft and one for addons, for example.
const [types, versions] = await Promise.all([request('/game/version-types'), request('/game/versions')])
  .catch((error) => fail(`${error.message}. Is CURSEFORGE_TOKEN a valid API token?`));
const slugs = new Map(types.map((type) => [type.id, type.slug]));
function id(name, type) {
  const match = versions.find((version) => version.name === name && type.test(slugs.get(version.gameVersionTypeID) ?? ''));
  return match?.id ?? fail(`CurseForge doesn't know ${name}.`);
}

for (const upload of uploads) {
  upload.metadata = {
    changelog,
    changelogType: 'markdown',
    displayName: upload.name,
    gameVersions: [
      ...upload.minecraft.map((name) => id(name, /^minecraft-\d/)),
      ...upload.loaders.map((name) => id(name, /^modloader$/)),
      id(`Java ${upload.java}`, /^java$/),
      ...['Client', 'Server'].map((name) => id(name, /^environment$/)),
    ],
    releaseType,
    ...(upload.needsFabricApi && { relations: { projects: [{ slug: 'fabric-api', type: 'requiredDependency' }] } }),
  };
}
if (!folder) {
  console.log(`Ready to upload ${uploads.length} files:`);
  uploads.forEach(({ file, minecraft, loaders }) => console.log(`  ${file}  (${minecraft.join(', ')}, ${loaders.join(', ')})`));
  process.exit(0);
}

// -------------------------------------------------------------------------------------------------------- Upload

const jars = new Map(readdirSync(folder, { recursive: true }).map(String).filter((path) => path.endsWith('.jar')).map((path) => [basename(path), join(folder, path)]));
const missing = uploads.filter(({ file }) => !jars.has(file));
if (missing.length) fail(`These files weren't built: ${missing.map(({ file }) => file).join(', ')}`);

const report = [`## ${mod.mod_name}, release ${mod.mod_revision}${dryRun ? ' (dry run)' : ''}`, '', '| File | Minecraft | Loader | Result |', '| --- | --- | --- | --- |'];
let failed = 0;
for (const { file, minecraft, loaders, metadata } of uploads) {
  let result = 'would be uploaded';
  if (dryRun) {
    console.log(`${file} would be uploaded with ${JSON.stringify({ ...metadata, changelog: `${changelog.length} characters` })}`);
  } else {
    const form = new FormData();
    form.append('metadata', JSON.stringify(metadata));
    form.append('file', new Blob([readFileSync(jars.get(file))], { type: 'application/java-archive' }), file);
    try {
      result = `uploaded as file ${(await request(`/projects/${project}/upload-file`, { method: 'POST', body: form })).id}`;
      console.log(`${file} ${result}`);
    } catch (error) {
      failed++;
      result = `failed. ${error.message}`;
      console.log(`::error::${file} ${result}`);
    }
  }
  report.push(`| ${file} | ${minecraft.join(', ')} | ${loaders.join(', ')} | ${result.replaceAll('|', '\\|').replaceAll('\n', ' ')} |`);
}
if (summary) appendFileSync(summary, `${report.join('\n')}\n`);
if (failed) fail(`${failed} of ${uploads.length} files failed. Start the workflow again for only those, because CurseForge accepts the same file twice.`);
