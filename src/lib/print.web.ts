/** Web: print an HTML document through a hidden frame (the browser offers "Save as PDF"). */
export async function printHTML(html: string): Promise<boolean> {
  try {
    const frame = document.createElement('iframe');
    frame.style.position = 'fixed';
    frame.style.width = '0';
    frame.style.height = '0';
    frame.style.border = '0';
    document.body.appendChild(frame);
    const doc = frame.contentWindow?.document;
    if (!doc || !frame.contentWindow) return false;
    doc.open();
    doc.write(html);
    doc.close();
    await new Promise((r) => setTimeout(r, 300));
    frame.contentWindow.focus();
    frame.contentWindow.print();
    setTimeout(() => frame.remove(), 2000);
    return true;
  } catch {
    return false;
  }
}
