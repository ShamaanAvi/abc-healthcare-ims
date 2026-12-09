/*
 * ============================================================================
 *  Project    : ABC Healthcare IMS - CI7250 CWK2 Practical Project
 *  Module     : scripts
 *  File       : generate-seed-images.mjs
 *  Author     : Shaamil
 *  Created    : 2026-12-09
 *  Purpose    : Generates synthetic, clearly labelled placeholder images for
 *               the demo seed data (one per modality). No real patient images
 *               are used. Pure Node.js (no npm packages): draws simple shapes
 *               and text into a greyscale buffer and encodes it as PNG.
 *  Design ref : PRD Section 9 (seed data), TRD Section 10
 *  Traces to  : FR5, FR6 (demo images), NFR2 (no real patient data)
 * ============================================================================
 *
 * Usage (from repo root):  node scripts/generate-seed-images.mjs [outputDir]
 * Default output dir:      seed/images
 */

import { deflateSync } from "node:zlib";
import { mkdirSync, writeFileSync } from "node:fs";
import { join } from "node:path";

/** Width and height of every generated image, in pixels. */
const IMAGE_SIZE = 512;
/** Each font pixel is drawn as a FONT_SCALE x FONT_SCALE block. */
const FONT_SCALE = 3;
/** Fixed seed so the images are identical on every run. */
const NOISE_SEED = 20261209;

/** 5x7 bitmap glyphs for the characters used in the labels. */
const GLYPHS = {
  A: ["01110", "10001", "10001", "11111", "10001", "10001", "10001"],
  B: ["11110", "10001", "10001", "11110", "10001", "10001", "11110"],
  C: ["01110", "10001", "10000", "10000", "10000", "10001", "01110"],
  D: ["11110", "10001", "10001", "10001", "10001", "10001", "11110"],
  E: ["11111", "10000", "10000", "11110", "10000", "10000", "11111"],
  F: ["11111", "10000", "10000", "11110", "10000", "10000", "10000"],
  G: ["01110", "10001", "10000", "10111", "10001", "10001", "01111"],
  H: ["10001", "10001", "10001", "11111", "10001", "10001", "10001"],
  I: ["01110", "00100", "00100", "00100", "00100", "00100", "01110"],
  L: ["10000", "10000", "10000", "10000", "10000", "10000", "11111"],
  M: ["10001", "11011", "10101", "10101", "10001", "10001", "10001"],
  N: ["10001", "11001", "10101", "10011", "10001", "10001", "10001"],
  O: ["01110", "10001", "10001", "10001", "10001", "10001", "01110"],
  P: ["11110", "10001", "10001", "11110", "10000", "10000", "10000"],
  R: ["11110", "10001", "10001", "11110", "10100", "10010", "10001"],
  S: ["01111", "10000", "10000", "01110", "00001", "00001", "11110"],
  T: ["11111", "00100", "00100", "00100", "00100", "00100", "00100"],
  U: ["10001", "10001", "10001", "10001", "10001", "10001", "01110"],
  X: ["10001", "10001", "01010", "00100", "01010", "10001", "10001"],
  Y: ["10001", "10001", "01010", "00100", "00100", "00100", "00100"],
  "-": ["00000", "00000", "00000", "11111", "00000", "00000", "00000"],
  " ": ["00000", "00000", "00000", "00000", "00000", "00000", "00000"],
};

/** Simple greyscale canvas backed by a byte array (0 = black, 255 = white). */
class GreyCanvas {
  constructor(size) {
    this.size = size;
    this.pixels = new Uint8Array(size * size);
  }

  setPixel(x, y, value) {
    if (x >= 0 && y >= 0 && x < this.size && y < this.size) {
      this.pixels[y * this.size + x] = Math.max(0, Math.min(255, Math.round(value)));
    }
  }

  getPixel(x, y) {
    return this.pixels[y * this.size + x];
  }

  /**
   * Fills an ellipse. `shade(dx, dy)` returns the grey level (or null to skip),
   * where dx/dy are the offsets from the centre normalised to -1..1.
   */
  fillEllipse(centreX, centreY, radiusX, radiusY, shade) {
    for (let y = Math.floor(centreY - radiusY); y <= centreY + radiusY; y++) {
      for (let x = Math.floor(centreX - radiusX); x <= centreX + radiusX; x++) {
        const dx = (x - centreX) / radiusX;
        const dy = (y - centreY) / radiusY;
        const value = dx * dx + dy * dy <= 1 ? shade(dx, dy) : null;
        if (value !== null) {
          this.setPixel(x, y, value); // null means "leave pixel unchanged"
        }
      }
    }
  }

  fillRect(left, top, width, height, value) {
    for (let y = top; y < top + height; y++) {
      for (let x = left; x < left + width; x++) {
        this.setPixel(x, y, value);
      }
    }
  }

  /** Draws text centred horizontally at the given top row. */
  drawTextCentred(text, top, value) {
    const charWidth = 6 * FONT_SCALE;
    const left = Math.floor((this.size - text.length * charWidth) / 2);
    [...text.toUpperCase()].forEach((character, index) => {
      const glyph = GLYPHS[character] ?? GLYPHS[" "];
      glyph.forEach((row, rowIndex) => {
        [...row].forEach((bit, colIndex) => {
          if (bit === "1") {
            this.fillRect(left + index * charWidth + colIndex * FONT_SCALE,
              top + rowIndex * FONT_SCALE, FONT_SCALE, FONT_SCALE, value);
          }
        });
      });
    });
  }

  /** Adds deterministic grain so the image looks less flat. */
  addNoise(amplitude) {
    let state = NOISE_SEED;
    for (let i = 0; i < this.pixels.length; i++) {
      state = (state * 1103515245 + 12345) & 0x7fffffff; // LCG
      const offset = ((state / 0x7fffffff) - 0.5) * amplitude;
      this.pixels[i] = Math.max(0, Math.min(255, this.pixels[i] + offset));
    }
  }

  /** Banner with the mandatory "SYNTHETIC SAMPLE" warning and a caption. */
  drawLabels(caption) {
    this.fillRect(0, 0, this.size, 40, 255);
    this.drawTextCentred("SYNTHETIC SAMPLE", 10, 0);
    this.fillRect(0, this.size - 72, this.size, 72, 255);
    this.drawTextCentred(caption, this.size - 64, 0);
    this.drawTextCentred("NOT FOR CLINICAL USE", this.size - 32, 0);
  }
}

/** CRC-32 as required by the PNG chunk format. */
const CRC_TABLE = Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
  return c >>> 0;
});

function crc32(buffer) {
  let crc = 0xffffffff;
  for (const byte of buffer) crc = CRC_TABLE[(crc ^ byte) & 0xff] ^ (crc >>> 8);
  return (crc ^ 0xffffffff) >>> 0;
}

function pngChunk(type, data) {
  const length = Buffer.alloc(4);
  length.writeUInt32BE(data.length);
  const typeAndData = Buffer.concat([Buffer.from(type, "ascii"), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(typeAndData));
  return Buffer.concat([length, typeAndData, crc]);
}

/** Encodes the canvas as an 8-bit greyscale PNG. */
function encodePng(canvas) {
  const header = Buffer.alloc(13);
  header.writeUInt32BE(canvas.size, 0);
  header.writeUInt32BE(canvas.size, 4);
  header[8] = 8; // bit depth
  header[9] = 0; // colour type: greyscale
  const rowLength = canvas.size + 1;
  const raw = Buffer.alloc(rowLength * canvas.size);
  for (let y = 0; y < canvas.size; y++) {
    raw[y * rowLength] = 0; // filter: none
    for (let x = 0; x < canvas.size; x++) raw[y * rowLength + 1 + x] = canvas.getPixel(x, y);
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    pngChunk("IHDR", header),
    pngChunk("IDAT", deflateSync(raw)),
    pngChunk("IEND", Buffer.alloc(0)),
  ]);
}

/** Chest X-ray style: bright torso, dark lungs, faint rib arcs, small bright spot. */
function drawXRayChest() {
  const canvas = new GreyCanvas(IMAGE_SIZE);
  canvas.fillEllipse(256, 280, 200, 190, (dx, dy) => 150 - 40 * (dx * dx + dy * dy));
  canvas.fillEllipse(180, 270, 70, 130, (dx, dy) => 45 + 30 * (dx * dx + dy * dy));
  canvas.fillEllipse(332, 270, 70, 130, (dx, dy) => 45 + 30 * (dx * dx + dy * dy));
  for (let rib = 0; rib < 6; rib++) {
    const ribY = 170 + rib * 38;
    canvas.fillEllipse(256, ribY, 170, 14, (dx, dy) => (dy < -0.6 ? 120 : null)); // upper rim only
  }
  canvas.fillEllipse(256, 260, 22, 150, () => 175); // spine
  canvas.fillEllipse(200, 300, 7, 7, () => 230); // synthetic finding
  canvas.addNoise(18);
  canvas.drawLabels("X-RAY CHEST");
  return canvas;
}

/** CT axial slice style: round body section, two dark lungs, bright nodule. */
function drawCtLung() {
  const canvas = new GreyCanvas(IMAGE_SIZE);
  canvas.fillEllipse(256, 256, 210, 160, (dx, dy) => 120 + 20 * (1 - dx * dx - dy * dy));
  canvas.fillEllipse(256, 256, 200, 150, () => 105);
  canvas.fillEllipse(175, 250, 70, 100, () => 20);
  canvas.fillEllipse(337, 250, 70, 100, () => 20);
  canvas.fillEllipse(256, 340, 26, 22, () => 210); // vertebra
  canvas.fillEllipse(256, 230, 34, 40, () => 140); // mediastinum
  canvas.fillEllipse(330, 220, 12, 11, () => 200); // synthetic nodule
  canvas.addNoise(14);
  canvas.drawLabels("CT LUNG");
  return canvas;
}

/** MRI brain style: skull ring, grey brain, ventricles, bright lesion. */
function drawMriBrain() {
  const canvas = new GreyCanvas(IMAGE_SIZE);
  canvas.fillEllipse(256, 260, 170, 200, () => 200); // scalp
  canvas.fillEllipse(256, 260, 155, 185, () => 40); // skull
  canvas.fillEllipse(256, 260, 145, 175, (dx, dy) => 130 + 25 * Math.cos(9 * dx) * Math.sin(7 * dy));
  canvas.fillEllipse(232, 250, 14, 45, () => 30); // ventricles
  canvas.fillEllipse(280, 250, 14, 45, () => 30);
  canvas.fillEllipse(310, 190, 20, 18, () => 235); // synthetic lesion
  canvas.addNoise(16);
  canvas.drawLabels("MRI BRAIN");
  return canvas;
}

const outputDir = process.argv[2] ?? join("seed", "images");
mkdirSync(outputDir, { recursive: true });

const images = {
  "xray-chest-sample.png": drawXRayChest,
  "ct-lung-sample.png": drawCtLung,
  "mri-brain-sample.png": drawMriBrain,
};

for (const [fileName, draw] of Object.entries(images)) {
  const target = join(outputDir, fileName);
  writeFileSync(target, encodePng(draw()));
  console.log(`wrote ${target}`);
}
