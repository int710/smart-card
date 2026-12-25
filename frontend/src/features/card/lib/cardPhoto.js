/** Card stores binary JPEG (not base64), at most 4096 bytes. */
export async function prepareCardPhoto(file) {
  if (!file || !["image/jpeg", "image/png", "image/webp"].includes(file.type))
    throw new Error("Chọn ảnh JPEG, PNG hoặc WebP.");
  if (file.size > 10 * 1024 * 1024) throw new Error("Ảnh nguồn tối đa 10 MB.");
  const bitmap = await createImageBitmap(file, {
    imageOrientation: "from-image",
  });
  try {
    if (bitmap.width * bitmap.height > 40_000_000)
      throw new Error("Ảnh nguồn quá lớn, hãy chọn ảnh dưới 40 megapixel.");
    const canvas = document.createElement("canvas"),
      context = canvas.getContext("2d");
    if (!context) throw new Error("Trình duyệt không hỗ trợ xử lý ảnh.");
    const crop = Math.min(bitmap.width, bitmap.height);
    for (const size of [160, 144, 128, 112, 96]) {
      canvas.width = canvas.height = size;
      context.fillStyle = "#fff";
      context.fillRect(0, 0, size, size);
      context.drawImage(
        bitmap,
        (bitmap.width - crop) / 2,
        (bitmap.height - crop) / 2,
        crop,
        crop,
        0,
        0,
        size,
        size,
      );
      let best;
      // Search the highest quality that fits; never silently truncate JPEG bytes.
      let low = 0.35,
        high = 0.9;
      for (let i = 0; i < 7; i++) {
        const quality = (low + high) / 2;
        const blob = await new Promise((resolve) =>
          canvas.toBlob(resolve, "image/jpeg", quality),
        );
        if (!blob) throw new Error("Không thể nén ảnh JPEG.");
        if (blob.size <= 4096) {
          best = blob;
          low = quality;
        } else high = quality;
      }
      if (best) {
        const bytes = new Uint8Array(await best.arrayBuffer());
        const base64 = btoa(String.fromCharCode(...bytes));
        return {
          base64,
          bytes: bytes.length,
          size,
          preview: `data:image/jpeg;base64,${base64}`,
        };
      }
    }
    throw new Error(
      "Ảnh có quá nhiều chi tiết để lưu trong 4 KB. Hãy chọn ảnh chân dung nền đơn giản.",
    );
  } finally {
    bitmap.close();
  }
}
