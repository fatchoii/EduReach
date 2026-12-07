import React from 'react';
import { safeUrl, slidesEmbed, youtubeEmbed } from '../../utils/format';

// Shows a lesson according to its content type: text, video, audio or slides.
export const LessonViewer = ({ lesson }) => {
  if (!lesson) return <p className="muted">Select a lesson to start.</p>;

  const { contentType, textContent, instructions, description } = lesson;
  // Links that are not http(s) are dropped here, whatever is stored in the database
  const contentUrl = safeUrl(lesson.contentUrl);
  const embed = youtubeEmbed(contentUrl);
  const slides = slidesEmbed(contentUrl);
  const hasMediaSection = contentType === 'VIDEO' || contentType === 'AUDIO' || contentType === 'SLIDES';
  const showDocumentFrame = (contentType === 'SLIDES' || contentType === 'TEXT') && contentUrl;
  const openHref =
    (contentType === 'SLIDES' || contentType === 'TEXT') &&
    slides.src &&
    !slides.src.startsWith('https://view.officeapps.live.com')
      ? slides.src
      : contentUrl;

  return (
    <div className="lesson">
      <h3>{lesson.title}</h3>
      {description && <p className="muted">{description}</p>}

      {contentType === 'VIDEO' && contentUrl && (embed ? (
        <iframe className="media" title={lesson.title} src={embed} allowFullScreen />
      ) : (
        <video className="media" src={contentUrl} controls />
      ))}

      {contentType === 'AUDIO' && contentUrl && (
        <audio className="media-audio" src={contentUrl} controls />
      )}

      {showDocumentFrame && (
        slides.isShortlink ? (
          <div className="muted" style={{ padding: '1rem', border: '1px dashed #ccc', borderRadius: '8px' }}>
            Canva shortlinks (<code>canva.link</code>) cannot be embedded directly. In Canva, click{' '}
            <b>Share → Public view link</b> (or <b>More → Embed → HTML embed code</b>) and paste the{' '}
            <code>canva.com/design/.../view</code> URL instead.
          </div>
        ) : slides.isExternalFile ? (
          <div className="muted" style={{ padding: '1rem', border: '1px dashed #ccc', borderRadius: '8px' }}>
            This e-book format (<code>.epub</code>) opens externally. Use <b>Open / Download file</b> below.
          </div>
        ) : (
          <iframe
            className="media"
            title={lesson.title}
            src={slides.src}
            allowFullScreen
            loading="lazy"
          />
        )
      )}

      {hasMediaSection && !contentUrl && (
        <p className="muted">No file or link has been attached to this lesson yet.</p>
      )}

      {contentUrl && (
        <p>
          <a href={openHref} target="_blank" rel="noreferrer">
            {contentType === 'TEXT' ? 'Open / Download e-book' : 'Open in a new tab'}
          </a>
        </p>
      )}

      {textContent && <div className="text-content">{textContent}</div>}
      {instructions && (
        <p>
          <b>How to:</b> {instructions}
        </p>
      )}
    </div>
  );
};