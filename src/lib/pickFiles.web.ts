// Web: pick photos or PDFs with the browser's file chooser (on phones this offers Camera too).
// Photos are shrunk to at most 1600 px and saved as JPEG so they stay small.
export type PickedFile = { name: string; mime: string; dataUrl: string; size: number };

const MAX_SIDE = 1600;

function readAsDataUrl(file: Blob): Promise<string> {
  return new Promise((resolve, reject) => {
    const reader = new FileReader();
    reader.onload = () => resolve(String(reader.result));
    reader.onerror = () => reject(reader.error);
    reader.readAsDataURL(file);
  });
}

async function shrinkImage(file: File): Promise<PickedFile> {
  const url = URL.createObjectURL(file);
  try {
    const img = new Image();
    await new Promise<void>((resolve, reject) => {
      img.onload = () => resolve();
      img.onerror = () => reject(new Error('image'));
      img.src = url;
    });
    const scale = Math.min(1, MAX_SIDE / Math.max(img.width, img.height));
    const w = Math.max(1, Math.round(img.width * scale));
    const h = Math.max(1, Math.round(img.height * scale));
    const canvas = document.createElement('canvas');
    canvas.width = w;
    canvas.height = h;
    const ctx = canvas.getContext('2d');
    if (!ctx) throw new Error('canvas');
    ctx.drawImage(img, 0, 0, w, h);
    const dataUrl = canvas.toDataURL('image/jpeg', 0.78);
    const name = file.name.replace(/\.[^.]+$/, '') + '.jpg';
    return { name, mime: 'image/jpeg', dataUrl, size: Math.round((dataUrl.length * 3) / 4) };
  } finally {
    URL.revokeObjectURL(url);
  }
}

/** Opens the file chooser. Must be called from a tap. Resolves with [] if cancelled. */
export function pickFiles(opts: { imagesOnly?: boolean; multiple?: boolean; camera?: boolean } = {}): Promise<PickedFile[]> {
  return new Promise((resolve) => {
    const input = document.createElement('input');
    input.type = 'file';
    input.accept = opts.imagesOnly ? 'image/*' : 'image/*,application/pdf';
    input.multiple = !!opts.multiple;
    if (opts.camera) input.setAttribute('capture', 'environment');
    input.style.display = 'none';
    input.onchange = async () => {
      const files = Array.from(input.files ?? []);
      const out: PickedFile[] = [];
      for (const f of files) {
        try {
          if (f.type.startsWith('image/')) out.push(await shrinkImage(f));
          else out.push({ name: f.name, mime: f.type || 'application/octet-stream', dataUrl: await readAsDataUrl(f), size: f.size });
        } catch {
          // skip unreadable files
        }
      }
      input.remove();
      resolve(out);
    };
    document.body.appendChild(input);
    input.click();
  });
}
