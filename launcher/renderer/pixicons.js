/* 12x12 pixel item icons for Flower "Enchanted". PIX.img(name) returns a data URL. */
(function () {
  const PAL = {
    G: '#5fbf3a', g: '#3f8f22', D: '#8a5a33', d: '#62401f', B: '#b07a3e', b: '#7a5126', K: '#2b2b2b', Y: '#ffd43a', y: '#c99a12',
    P: '#8a3cff', p: '#5a1fc0', L: '#e9d9ff', W: '#ffffff', R: '#e23b3b', r: '#8f1f1f', S: '#9aa4b8', s: '#5d6678', O: '#f08a2c', o: '#a6531a',
    C: '#55ffff', c: '#1fa8b8', M: '#ff7de9', m: '#b23fb0', E: '#2a1f40', N: '#14101c', A: '#c48bff', T: '#f0ecbe', t: '#b9b07a',
  };
  const ICONS = {
    home: ['GGGGGGGGGGGG','GgGGGgGGgGGG','gGgGgDgGgDgG','DgDgDDDgDDgD','DDDdDDDDdDDD','DdDDDdDDDDdD','DDDDDDdDDDDD','DDdDDDDDDdDD','DDDDDdDDDDDD','dDDDDDDDdDDD','DDDdDDDDDDDd','dddddddddddd'],
    stack: ['............','.bbbbbbbbbb.','bBBBBBBBBBBb','bBBBBBBBBBBb','bBBBBBBBBBBb','bbbbbKKbbbbb','bBBBBKYBBBBb','bBBBBBBBBBBb','bBBBBBBBBBBb','bBBBBBBBBBBb','bbbbbbbbbbbb','............'],
    mods: ['..pppppppp..','.pPPPPPPPPp.','.pPLLPPPPPp.','.pPLPPPAPPp.','.pPPPPAAAPp.','.pPPPPPAPPp.','.pPPAPPPPPp.','.pPAAAPPPPp.','.pPPAPPPPPp.','.pPPPPPPPPp.','.pLLLLLLLLp.','..pppppppp..'],
    compass: ['....yyyy....','..yyYYYYyy..','.yYSSSSSSYy.','.ySSSSRSSSy.','yYSSSSRrSSYy','yYSSSRRSSSYy','yYSSSSWSSSYy','yYSSSWWSSSYy','.ySSSWSSSSy.','.yYSSSSSSYy.','..yyYYYYyy..','....yyyy....'],
    shirt: ['..CC....CC..','.CccC..CccC.','CccccCCccccC','CcccccccccccC'.slice(0,12),'.CccccccccC.','..CccccccC..','..CccccccC..','..CccccccC..','..CccccccC..','..CccCCccC..','..CCC..CCC..','............'],
    server: ['oooooooooooo','oOOOOOOOOOOo','oOooooooooOo','oOoKKKKKKoOo','oOoKCKKKKoOo','oOoKKCKKKoOo','oOoKCKKKKoOo','oOoKKKKKKoOo','oOooooooooOo','oOOOOOOOOOOo','oooooooooooo','............'],
    gear: ['....ssss....','..s.SSSS.s..','.sSSSSSSSSs.','..SSssssSS..','sSSs....sSSs','sSs......sSs','sSs......sSs','sSSs....sSSs','..SSssssSS..','.sSSSSSSSSs.','..s.SSSS.s..','....ssss....'],
    pearl: ['....cccc....','..ccCCCCcc..','.cCCWWCCCCc.','.cCWWCCCCCc.','cCCWCCCCCCCc','cCCCCCCCCCCc','cCCCCCCCCcCc','cCCCCCCCcCCc','.cCCCCCCCCc.','.ccCCCCCCcc.','..cccccccc..','............'],
    sword: ['..........SW','.........SWS','........SWS.','.......SWS..','......SWS...','.d...SWS....','..d.SWS.....','...dWS......','...ddd......','..dD.dd.....','.dD.........','dD..........'],
    flower: ['....M..M....','...MmMMmM...','..MmMYYMmM..','...MYyyYM...','..MmMYYMmM..','...MmMMmM...','....M..M....','.....GG.....','...g.GG.....','....gGG.g...','.....GGg....','.....GG.....'],
  };
  const cache = {};
  window.PIX = {
    img(name, scale = 3) {
      const key = name + scale; if (cache[key]) return cache[key];
      const m = ICONS[name]; const c = document.createElement('canvas'); c.width = 12 * scale; c.height = 12 * scale;
      const g = c.getContext('2d');
      m.forEach((row, y) => [...row].forEach((ch, x) => { if (PAL[ch]) { g.fillStyle = PAL[ch]; g.fillRect(x * scale, y * scale, scale, scale); } }));
      return (cache[key] = c.toDataURL());
    },
    /* obsidian texture tile (16px, used at 3x) */
    obsidian() {
      const c = document.createElement('canvas'); c.width = 16; c.height = 16; const g = c.getContext('2d');
      const h = (x, y) => { const s = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453; return s - Math.floor(s); };
      for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
        const v = h(x, y);
        g.fillStyle = v > 0.93 ? '#3b2a58' : v > 0.8 ? '#241a36' : v > 0.45 ? '#150f21' : '#100b19';
        g.fillRect(x, y, 1, 1);
      }
      return c.toDataURL();
    },
  };
})();
