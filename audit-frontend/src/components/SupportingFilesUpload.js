import React, { useEffect, useRef, useState } from 'react';
import './SupportingFilesUpload.css';

const API_BASE_URL = 'http://localhost:8081/api';

const MAX_FILE_SIZE_MB = 50;

/**
 * Uploads the given array of files against one recommendation in a single
 * multipart request. Returns the parsed response ({ uploaded, rejected }).
 * Self-contained: it performs its own fetch and sends the JWT + user email
 * headers so the backend can authorise and audit the upload.
 */
export const uploadSupportingFiles = async (files, recommendationId) => {
  const formData = new FormData();
  files.forEach((f) => formData.append('files', f));
  const headers = {};
  const token = localStorage.getItem('jwtToken');
  if (token) headers.Authorization = `Bearer ${token}`;
  const email = localStorage.getItem('userEmail');
  if (email) headers['X-User-Email'] = email;

  const response = await fetch(
    `${API_BASE_URL}/supporting-files/recommendation/${recommendationId}/upload-multiple`,
    { method: 'POST', headers, body: formData }
  );

  if (!response.ok) {
    let message = 'Failed to upload supporting files';
    try {
      const err = await response.json();
      if (err && err.message) message = err.message;
    } catch { /* ignore */ }
    throw new Error(message);
  }

  return await response.json();
};

// Maps a file to an icon kind based on its extension.
// Rare/unknown extensions fall back to the generic document icon.
const getFileKind = (file) => {
  const name = file.name || '';
  const ext = (name.split('.').pop() || '').toLowerCase();
  if (ext === 'pdf') return 'pdf';
  if (ext === 'doc' || ext === 'docx') return 'word';
  if (ext === 'xls' || ext === 'xlsx') return 'excel';
  if (ext === 'csv') return 'csv';
  if (ext === 'jpg' || ext === 'jpeg' || ext === 'png' || ext === 'gif' ||
      ext === 'bmp' || ext === 'webp' || ext === 'svg' || ext === 'tiff' || ext === 'heic') return 'image';
  if (ext === 'zip' || ext === 'rar' || ext === '7z' || ext === 'tar' || ext === 'gz') return 'archive';
  if (ext === 'msg') return 'email';
  if (ext === 'txt' || ext === 'md' || ext === 'log') return 'text';
  return 'generic';
};

const formatFileSize = (bytes) => {
  if (!bytes && bytes !== 0) return '';
  if (bytes === 0) return '0 Bytes';
  const k = 1024;
  const sizes = ['Bytes', 'KB', 'MB', 'GB'];
  const i = Math.floor(Math.log(bytes) / Math.log(k));
  return `${Math.round((bytes / Math.pow(k, i)) * 100) / 100} ${sizes[i]}`;
};

const UploadCloudIcon = () => (
  <svg width="20" height="20" viewBox="0 0 24 24" fill="none"
    stroke="currentColor" strokeWidth="1.8" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <path d="M4 14.899A7 7 0 1 1 15.71 8h1.79a4.5 4.5 0 0 1 2.5 8.242" />
    <path d="M12 12v9" />
    <path d="m16 16-4-4-4 4" />
  </svg>
);

const XIcon = () => (
  <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor"
    strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round" aria-hidden="true">
    <line x1="18" y1="6" x2="6" y2="18" />
    <line x1="6" y1="6" x2="18" y2="18" />
  </svg>
);

const FileTypeIcon = ({ kind }) => {
  const themes = {
    pdf: { color: '#2563eb', label: 'PDF' },
    word: { color: '#2563eb', label: 'DOC' },
    excel: { color: '#16a34a', label: 'XLS' },
    csv: { color: '#16a34a', label: 'CSV' },
    image: { color: '#7c3aed', label: 'IMG' },
    archive: { color: '#d97706', label: 'ZIP' },
    email: { color: '#0f766e', label: 'MSG' },
    text: { color: '#475569', label: 'TXT' },
    generic: { color: '#6b7280', label: '' },
  };
  const theme = themes[kind] || themes.generic;
  const { color, label } = theme;

  return (
    <svg className="file-type-icon" width="26" height="26" viewBox="0 0 24 24" aria-hidden="true">
      <path d="M14 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V8z" fill="#ffffff" stroke="#cbd5e1" strokeWidth="1.3" />
      <path d="M14 2v6h6" fill="none" stroke="#cbd5e1" strokeWidth="1.3" />
      {label && (
        <text x="12" y="14.5" textAnchor="middle" fontSize="4.6" fontWeight="bold" fill={color}>{label}</text>
      )}
      <rect x="6.8" y="10.5" width="10.4" height="1.4" rx="0.7" fill={color} opacity="0.95" />
      <rect x="6.8" y="13.2" width="7" height="1.4" rx="0.7" fill={color} opacity="0.5" />
    </svg>
  );
};

/**
 * Controlled, modern drag-and-drop multi-file selector for ONE finding's
 * supporting files. Staged files live in the parent's finding object (via
 * `files` / `onChange`) so each array maps explicitly to its finding item in
 * the form state. No `accept` attribute — all file extensions/MIME types are
 * allowed. Includes hover/dragover states, a staging progress bar, and a
 * fade-in file-card list with per-card remove buttons.
 *
 * Props:
 *   - files     : File[] (controlled — the parent's finding.supportingFiles)
 *   - onChange  : (nextFiles: File[]) => void
 *   - id        : unique id for the input + label association
 *   - disabled  : bool
 *   - maxFiles  : number
 *   - maxSizeMB : number
 */
const SupportingFilesUpload = ({ files = [], onChange, id = 'supportingFiles', disabled = false, maxFiles = 10, maxSizeMB = MAX_FILE_SIZE_MB }) => {
  const [dragOver, setDragOver] = useState(false);
  const [staging, setStaging] = useState(false);
  const inputRef = useRef(null);
  const stagingTimerRef = useRef(null);

  useEffect(() => () => {
    if (stagingTimerRef.current) clearTimeout(stagingTimerRef.current);
  }, []);

  const addFiles = (incoming) => {
    if (!incoming || incoming.length === 0) return;
    if (stagingTimerRef.current) clearTimeout(stagingTimerRef.current);

    setStaging(true);
    const next = [...(files || [])];
    for (const f of Array.from(incoming)) {
      if (f.size <= 0) continue;
      if (f.size > maxSizeMB * 1024 * 1024) continue;
      const duplicate = next.some((e) => e.name === f.name && e.size === f.size);
      if (duplicate) continue;
      if (next.length >= maxFiles) break;
      next.push(f);
    }
    if (onChange) onChange(next);

    stagingTimerRef.current = window.setTimeout(() => setStaging(false), 450);
  };

  const removeFile = (index) => {
    if (disabled) return;
    if (onChange) onChange((files || []).filter((_, i) => i !== index));
  };

  return (
    <div className="supporting-files-upload">
      <div
        className={`drop-zone${dragOver ? ' dragover' : ''}${disabled ? ' disabled' : ''}`}
        onDragEnter={(e) => { if (!disabled) e.preventDefault(); }}
        onDragOver={(e) => { e.preventDefault(); if (!disabled) setDragOver(true); }}
        onDragLeave={() => setDragOver(false)}
        onDrop={(e) => {
          e.preventDefault();
          setDragOver(false);
          if (!disabled) addFiles(e.dataTransfer.files);
        }}
        onClick={() => { if (!disabled) inputRef.current && inputRef.current.click(); }}
        role="button"
        aria-label="Drag and drop supporting files here, or browse"
        tabIndex={disabled ? -1 : 0}
        onKeyDown={(e) => {
          if (!disabled && (e.key === 'Enter' || e.key === ' ')) {
            e.preventDefault();
            inputRef.current && inputRef.current.click();
          }
        }}
      >
        <span className="drop-zone-icon-wrap">
          <UploadCloudIcon />
        </span>
        <span className="drop-zone-texts">
          <p className="drop-zone-text">
            Drag and drop supporting files here, or <span className="drop-zone-browse">browse</span>
          </p>
          <p className="drop-zone-sub">Supports all file extensions up to {maxSizeMB} MB</p>
        </span>

        <input
          ref={inputRef}
          type="file"
          id={id}
          multiple
          className="drop-zone-input"
          onChange={(e) => { addFiles(e.target.files); e.target.value = ''; }}
          disabled={disabled}
          tabIndex={-1}
        />
      </div>

      {staging && (
        <div className="staging-progress" role="progressbar" aria-label="Staging files">
          <div className="staging-progress-bar" />
        </div>
      )}

      {(files || []).length > 0 && (
        <ul className="file-list">
          {(files || []).map((file, index) => (
            <li key={`${file.name}-${file.size}-${index}`} className="file-card">
              <FileTypeIcon kind={getFileKind(file)} />
              <div className="file-card-info">
                <span className="file-card-name" title={file.name}>{file.name}</span>
                <span className="file-card-size">{formatFileSize(file.size)}</span>
              </div>
              <button
                type="button"
                className="file-card-remove"
                onClick={() => removeFile(index)}
                disabled={disabled}
                aria-label={`Remove ${file.name}`}
                title="Delete file"
              >
                <XIcon />
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
};

export default SupportingFilesUpload;
