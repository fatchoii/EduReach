// "PENDING_REVIEW" -> "Pending review"
export const statusLabel = (s) => (s ? s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, ' ') : '');

export const formatDate = (v) => (v ? new Date(v).toLocaleDateString() : '-');
export const formatDateTime = (v) => (v ? new Date(v).toLocaleString() : '-');

const pad = (n) => String(n).padStart(2, '0');

// Local time without a time zone ("2026-11-10T20:15:00"), the format the backend expects.
export const toLocalIso = (d = new Date()) =>
  `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;

export const formatBytes = (n) => {
  if (n < 1024) return `${n} B`;
  if (n < 1048576) return `${(n / 1024).toFixed(1)} KB`;
  return `${(n / 1048576).toFixed(2)} MB`;
};

export const uid = () =>
  window.crypto && window.crypto.randomUUID
    ? window.crypto.randomUUID()
    : `${Date.now()}-${Math.random().toString(16).slice(2)}`;

// YouTube links cannot play in a <video> tag; turn them into an embeddable address.
export const youtubeEmbed = (url) => {
  if (!url) return null;
  const match = url.match(/(?:youtube\.com\/watch\?v=|youtu\.be\/|youtube\.com\/embed\/)([\w-]{6,})/);
  return match ? `https://www.youtube.com/embed/${match[1]}` : null;
};

// Canva, Google Slides, PDFs, and uploaded Office presentations/documents
export const slidesEmbed = (url) => {
  if (!url) return { src: '', isShortlink: false, isExternalFile: false };
  let clean = url.trim();

  // If the user pasted the full <iframe ... src="..."> HTML embed code, extract just the src URL
  const iframeSrcMatch = clean.match(/<iframe[^>]+src=["']([^"']+)["']/i);
  if (iframeSrcMatch) {
    clean = iframeSrcMatch[1].trim();
  }

  // Shortlinks like https://canva.link/... cannot be embedded in an iframe directly
  if (/^https?:\/\/(www\.)?canva\.link\//i.test(clean)) {
    return { src: '', isShortlink: true, isExternalFile: false };
  }

  // Match Canva URLs with either 1 segment (/design/ID/view) or 2 segments (/design/ID/TOKEN/edit)
  const canvaMatch = clean.match(
    /^(https?:\/\/(?:www\.)?canva\.com\/design\/[A-Za-z0-9_-]+(?:\/[A-Za-z0-9_-]+)?)\/(?:view|edit|watch)(?:\?.*)?$/i
  );
  if (canvaMatch) {
    return { src: `${canvaMatch[1]}/view?embed`, isShortlink: false, isExternalFile: false };
  }

  // Convert Google Slides links (/edit, /view, /preview, or /pub) to /embed
  const gSlidesMatch = clean.match(
    /^(https?:\/\/docs\.google\.com\/presentation\/d\/[A-Za-z0-9_-]+)\/(?:edit|view|preview|pub)(?:\?.*)?$/i
  );
  if (gSlidesMatch) {
    return { src: `${gSlidesMatch[1]}/embed`, isShortlink: false, isExternalFile: false };
  }

  // Uploaded PowerPoint / Word files: use Microsoft Office Web Viewer for public URLs
  if (/\.(ppt|pptx|doc|docx)(?:\?.*)?$/i.test(clean)) {
    const encoded = encodeURIComponent(clean);
    return {
      src: `https://view.officeapps.live.com/op/embed.aspx?src=${encoded}`,
      isShortlink: false,
      isExternalFile: false,
    };
  }

  // EPUB or plain text files cannot render natively inside an iframe
  if (/\.epub(?:\?.*)?$/i.test(clean)) {
    return { src: clean, isShortlink: false, isExternalFile: true };
  }

  return { src: clean, isShortlink: false, isExternalFile: false };
};