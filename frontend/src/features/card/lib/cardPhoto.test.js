import test from "node:test";
import assert from "node:assert/strict";
import { prepareCardPhoto } from "./cardPhoto.js";

test("invalid image type and source size are rejected before decoding", async () => {
  let decoded = false;
  globalThis.createImageBitmap = async () => {
    decoded = true;
  };
  await assert.rejects(
    prepareCardPhoto({ type: "image/svg+xml", size: 10 }),
    /JPEG/,
  );
  await assert.rejects(
    prepareCardPhoto({ type: "image/jpeg", size: 11 * 1024 * 1024 }),
    /10 MB/,
  );
  assert.equal(decoded, false);
});

test("compression finds a JPEG under 4096 bytes and closes its decoded bitmap", async () => {
  let closed = false,
    canvas,
    crop;
  globalThis.createImageBitmap = async () => ({
    width: 600,
    height: 400,
    close: () => {
      closed = true;
    },
  });
  globalThis.document = {
    createElement() {
      return (canvas = {
        getContext() {
          return {
            fillRect() {},
            drawImage(...args) {
              crop = args.slice(1);
            },
          };
        },
        toBlob(callback, type, quality) {
          assert.equal(type, "image/jpeg");
          callback(
            new Blob([new Uint8Array(Math.round(quality * 7000))], { type }),
          );
        },
      });
    },
  };
  const image = await prepareCardPhoto({ type: "image/png", size: 20000 });
  assert.ok(image.bytes <= 4096 && image.bytes > 3900);
  assert.equal(atob(image.base64).length, image.bytes);
  assert.equal(canvas.width, 160);
  assert.deepEqual(crop, [100, 0, 400, 400, 0, 0, 160, 160]);
  assert.equal(closed, true);
});

test("oversize output is never truncated and all permitted dimensions are tried", async () => {
  let closed = false;
  const dimensions = new Set();
  globalThis.createImageBitmap = async () => ({
    width: 800,
    height: 800,
    close: () => {
      closed = true;
    },
  });
  globalThis.document = {
    createElement() {
      return {
        getContext() {
          return { fillRect() {}, drawImage() {} };
        },
        toBlob(callback) {
          dimensions.add(this.width);
          callback(new Blob([new Uint8Array(4097)]));
        },
      };
    },
  };
  await assert.rejects(
    prepareCardPhoto({ type: "image/jpeg", size: 10000 }),
    /quá nhiều chi tiết/,
  );
  assert.deepEqual([...dimensions], [160, 144, 128, 112, 96]);
  assert.equal(closed, true);
});

test("decode resources are released even when canvas encoding fails", async () => {
  let closed = false;
  globalThis.createImageBitmap = async () => ({
    width: 128,
    height: 128,
    close: () => {
      closed = true;
    },
  });
  globalThis.document = {
    createElement() {
      return {
        getContext() {
          return { fillRect() {}, drawImage() {} };
        },
        toBlob(callback) {
          callback(null);
        },
      };
    },
  };
  await assert.rejects(
    prepareCardPhoto({ type: "image/jpeg", size: 10000 }),
    /Không thể nén/,
  );
  assert.equal(closed, true);
});
