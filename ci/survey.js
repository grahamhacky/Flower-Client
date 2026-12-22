/* CI: which speed mods have a build for 1.21.11, straight from Modrinth. */
(async () => {
  const slugs = 'sodium lithium ferrite-core immediatelyfast badoptimizations entityculling krypton modernfix modernfix-mvus c2me-fabric scalablelux nvidium dynamic-fps sodium-extra noisium threadtweak enhanced-block-entities ebe particle-core particle-culling sodium-leaf-culling cull-leaves vmp-fabric exordium moonrise-opt clumps fastquit language-reload better-block-entities async-particles asyncparticles model-gap-fix smooth-boot-fabric smoothboot ksyxis alternate-current packet-fixer vulkanmod acceleratedrendering accelerated-rendering ixeris redirected entity-view-distance chunks-fade-in raised flerovium starlight distanthorizons bobby lazy-language-loader ukulib'.split(' ');
  for (const s of slugs) {
    try {
      const p = await (await fetch('https://api.modrinth.com/v2/project/' + s)).json();
      const v = await (await fetch(`https://api.modrinth.com/v2/project/${s}/version?loaders=%5B%22fabric%22%5D&game_versions=%5B%221.21.11%22%5D`)).json();
      const x = v.find((a) => a.version_type === 'release') || v[0];
      const dep = x ? (await Promise.all(x.dependencies.filter((d) => d.dependency_type === 'required' && d.project_id).map(async (d) => (await (await fetch('https://api.modrinth.com/v2/project/' + d.project_id)).json()).slug))).join(' ') : '';
      console.log([s, p.title, p.downloads, p.client_side, p.license && p.license.id, x ? x.version_number + ' ' + x.version_type + ' ' + x.date_published.slice(0, 10) : 'NO BUILD', 'needs: ' + dep, (p.description || '').slice(0, 130)].join(' | '));
    } catch (e) { console.log(s, 'missing'); }
  }
  for (const q of ['fps', 'performance', 'optimization', 'render']) {
    const r = await (await fetch(`https://api.modrinth.com/v2/search?query=${q}&limit=60&index=downloads&facets=${encodeURIComponent('[["project_type:mod"],["categories:optimization"],["categories:fabric"],["versions:1.21.11"],["client_side:required","client_side:optional"]]')}`)).json();
    console.log('search', q, r.hits.map((h) => h.slug + ':' + Math.round(h.downloads / 1e6) + 'M').join(' '));
  }
})();
