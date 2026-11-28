'use strict';
/* Minimal front-view skin renderer. Draws the head, torso, arms and legs
   (base + overlay layers) from a 64x64 (or legacy 64x32) Minecraft skin. No
   pixel readback, so it works for both local files and remote textures. */
(function () {
  // Front-face UV rects [sx, sy, sw, sh] for classic (4px) arms.
  function parts(armW, legacy) {
    const p = {
      head: [8, 8, 8, 8], headO: [40, 8, 8, 8],
      torso: [20, 20, 8, 12], torsoO: [20, 36, 8, 12],
      rArm: [44, 20, armW, 12], rArmO: [44, 36, armW, 12],
      rLeg: [4, 20, 4, 12], rLegO: [4, 36, 4, 12],
      // The second arm/leg live in the lower half, which legacy 64x32 skins lack.
      lArm: legacy ? [44, 20, armW, 12] : [36, 52, armW, 12],
      lArmO: legacy ? null : [52, 52, armW, 12],
      lLeg: legacy ? [4, 20, 4, 12] : [20, 52, 4, 12],
      lLegO: legacy ? null : [4, 52, 4, 12],
    };
    return p;
  }

  function render(canvas, img, variant) {
    const legacy = img.naturalHeight === 32;
    const armW = variant === 'slim' ? 3 : 4;
    const P = parts(armW, legacy);
    const unit = 10; // device px per skin px
    const totalW = armW + 8 + armW;
    const totalH = 32;
    const dpr = window.devicePixelRatio || 1;
    canvas.width = totalW * unit * dpr;
    canvas.height = totalH * unit * dpr;
    canvas.style.width = totalW * unit + 'px';
    canvas.style.height = totalH * unit + 'px';
    const ctx = canvas.getContext('2d');
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
    ctx.imageSmoothingEnabled = false;
    ctx.clearRect(0, 0, canvas.width, canvas.height);

    // destination boxes [dx, dy, dw, dh] in skin-px
    const L = {
      head: [armW, 0, 8, 8],
      torso: [armW, 8, 8, 12],
      rArm: [0, 8, armW, 12],
      lArm: [armW + 8, 8, armW, 12],
      rLeg: [armW, 20, 4, 12],
      lLeg: [armW + 4, 20, 4, 12],
    };
    const draw = (uv, box) => {
      if (!uv) return;
      ctx.drawImage(img, uv[0], uv[1], uv[2], uv[3], box[0] * unit, box[1] * unit, box[2] * unit, box[3] * unit);
    };
    // base layer
    draw(P.rLeg, L.rLeg); draw(P.lLeg, L.lLeg);
    draw(P.rArm, L.rArm); draw(P.lArm, L.lArm);
    draw(P.torso, L.torso); draw(P.head, L.head);
    // overlay layer (hat / jacket / sleeves)
    draw(P.rLegO, L.rLeg); draw(P.lLegO, L.lLeg);
    draw(P.rArmO, L.rArm); draw(P.lArmO, L.lArm);
    draw(P.torsoO, L.torso); draw(P.headO, L.head);
  }

  // Loads an image (local path or URL) then renders it. Returns a promise.
  function renderFrom(canvas, src, variant) {
    return new Promise((resolve, reject) => {
      const img = new Image();
      img.onload = () => { try { render(canvas, img, variant); resolve(); } catch (e) { reject(e); } };
      img.onerror = () => reject(new Error('Could not load skin image.'));
      img.src = src;
    });
  }

  window.FlowerSkin = { render, renderFrom };
})();
