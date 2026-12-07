import React, { useState } from 'react';
import { upload } from '../../services/api';
import { lessons } from '../../services/contentService';
import { Badge } from '../common/Badge';
import { Button } from '../common/Button';
import { Card } from '../common/Card';
import { FormInput } from '../common/FormInput';
import { LessonViewer } from '../common/LessonViewer';
import { safeUrl, slidesEmbed, statusLabel, youtubeEmbed } from '../../utils/format';

const TYPES = ['TEXT', 'VIDEO', 'AUDIO', 'SLIDES'];

const ACCEPT_BY_TYPE = {
  TEXT: '.pdf,.epub,.doc,.docx,.txt',
  VIDEO: 'video/mp4,video/webm,video/quicktime,.mp4,.webm,.mov',
  AUDIO: 'audio/mpeg,audio/wav,audio/ogg,audio/mp4,.mp3,.wav,.ogg,.m4a',
  SLIDES: '.pdf,.ppt,.pptx',
};

const UPLOAD_HINT_BY_TYPE = {
  TEXT: 'Upload e-book or document (PDF, EPUB, DOC, DOCX, TXT)',
  VIDEO: 'Upload video file (MP4, WebM, MOV)',
  AUDIO: 'Upload audio file (MP3, WAV, OGG, M4A)',
  SLIDES: 'Upload presentation (PDF, PPT, PPTX)',
};

/** Create or edit one lesson (text, video, audio or slides), preview it, and publish it. */
export const LessonEditor = ({ moduleId, lesson, defaultType = 'TEXT', onSaved, onCancel }) => {
  const [f, setF] = useState({
    title: lesson ? lesson.title : '',
    description: lesson ? lesson.description || '' : '',
    instructions: lesson ? lesson.instructions || '' : '',
    textContent: lesson ? lesson.textContent || '' : '',
    contentType: lesson ? lesson.contentType || 'TEXT' : defaultType,
    contentUrl: lesson ? lesson.contentUrl || '' : '',
    durationMinutes: lesson && lesson.durationMinutes ? lesson.durationMinutes : '',
    downloadable: lesson ? lesson.downloadable !== false : true,
  });
  const [busy, setBusy] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [uploadedName, setUploadedName] = useState('');
  const [error, setError] = useState('');

  const set = (k) => (e) => setF({ ...f, [k]: e.target.value });

  const handleFileUpload = async (e) => {
    const file = e.target.files && e.target.files[0];
    if (!file) return;
    setUploading(true);
    setError('');
    try {
      const res = await upload('/api/files/upload', file);
      setF((prev) => ({
        ...prev,
        contentUrl: res.url,
        title: prev.title.trim() ? prev.title : file.name.replace(/\.[^/.]+$/, ''),
      }));
      setUploadedName(res.fileName || file.name);
    } catch (ex) {
      setError(ex.message);
    } finally {
      setUploading(false);
      e.target.value = '';
    }
  };

  const save = async (publish) => {
    if (!f.title.trim()) return setError('Give the lesson a title.');
    setBusy(true);
    setError('');
    try {
      let cleanUrl = f.contentUrl.trim() || null;

      if (cleanUrl && (f.contentType === 'SLIDES' || f.contentType === 'TEXT')) {
        const { src, isShortlink } = slidesEmbed(cleanUrl);
        if (isShortlink) {
          setBusy(false);
          return setError(
            'Canva shortlinks (canva.link) cannot be embedded. Use Share → Public view link (canva.com/design/.../view) or Canva’s HTML embed code instead.'
          );
        }
        if (src) cleanUrl = src;
      } else if (cleanUrl && f.contentType === 'VIDEO') {
        const yt = youtubeEmbed(cleanUrl);
        if (yt) cleanUrl = yt;
      }

      if (cleanUrl && !safeUrl(cleanUrl)) {
        setBusy(false);
        return setError('The lesson link must be a web address starting with http:// or https://.');
      }

      const payload = {
        ...(lesson || {}),
        moduleId,
        title: f.title.trim(),
        description: f.description,
        instructions: f.instructions,
        textContent: f.textContent,
        contentType: f.contentType,
        contentUrl: cleanUrl,
        durationMinutes: f.durationMinutes === '' ? null : Number(f.durationMinutes),
        downloadable: f.downloadable,
      };
      const saved = lesson ? await lessons.update(lesson.id, payload) : await lessons.create(payload);
      if (publish) await lessons.setPublished(saved.id, true);
      onSaved();
    } catch (ex) {
      setError(ex.message);
    } finally {
      setBusy(false);
    }
  };

  const unpublish = async () => {
    setBusy(true);
    try {
      await lessons.setPublished(lesson.id, false);
      onSaved();
    } catch (ex) {
      setError(ex.message);
    } finally {
      setBusy(false);
    }
  };

  const remove = async () => {
    if (!window.confirm('Delete this lesson?')) return;
    setBusy(true);
    try {
      await lessons.remove(lesson.id);
      onSaved();
    } catch (ex) {
      setError(ex.message);
    } finally {
      setBusy(false);
    }
  };

  const isText = f.contentType === 'TEXT';

  return (
    <div className="grid2">
      <Card
        title={lesson ? 'Edit lesson' : 'New lesson'}
        right={lesson && <Badge t={statusLabel(lesson.status)} />}
      >
        {error && <p className="err">{error}</p>}
        <FormInput label="Title" value={f.title} onChange={set('title')} />
        <FormInput label="Content type">
          <select value={f.contentType} onChange={set('contentType')}>
            {TYPES.map((t) => (
              <option key={t} value={t}>
                {statusLabel(t)}
              </option>
            ))}
          </select>
        </FormInput>

        <FormInput
          label={isText ? 'E-book / PDF link (optional)' : `${statusLabel(f.contentType)} link (URL)`}
          placeholder="https://... or upload a file below"
          value={f.contentUrl}
          onChange={set('contentUrl')}
        />

        <FormInput label={UPLOAD_HINT_BY_TYPE[f.contentType]}>
          <input
            type="file"
            accept={ACCEPT_BY_TYPE[f.contentType]}
            disabled={uploading || busy}
            onChange={handleFileUpload}
          />
          {uploading && <span className="muted">Uploading to Supabase Storage...</span>}
          {!uploading && uploadedName && (
            <span className="muted">Uploaded: {uploadedName}</span>
          )}
        </FormInput>

        <FormInput label={!isText ? 'Notes shown under the media (optional)' : 'Lesson text'}>
          <textarea value={f.textContent} onChange={set('textContent')} />
        </FormInput>
        <FormInput label="Short description" value={f.description} onChange={set('description')} />
        <FormInput label="How to (instructions)" value={f.instructions} onChange={set('instructions')} />
        <div className="row">
          <FormInput
            label="Minutes"
            type="number"
            min="0"
            value={f.durationMinutes}
            onChange={set('durationMinutes')}
          />
          <label>
            <input
              type="checkbox"
              checked={f.downloadable}
              onChange={(e) => setF({ ...f, downloadable: e.target.checked })}
            />{' '}
            Learners can download for offline use
          </label>
        </div>
        <div className="row">
          <Button disabled={busy || uploading} onClick={() => save(false)}>
            Save draft
          </Button>
          <Button v="ghost" disabled={busy || uploading} onClick={() => save(true)}>
            Save and publish
          </Button>
          {lesson && lesson.status === 'PUBLISHED' && (
            <Button v="ghost" disabled={busy || uploading} onClick={unpublish}>
              Unpublish
            </Button>
          )}
          {lesson && (
            <Button v="danger" disabled={busy || uploading} onClick={remove}>
              Delete
            </Button>
          )}
          <Button v="ghost" onClick={onCancel}>
            Close
          </Button>
        </div>
      </Card>

      <Card title="Content preview">
        <LessonViewer lesson={{ ...f, title: f.title || 'Untitled lesson' }} />
      </Card>
    </div>
  );
};