import React from 'react';
import { Modal, Form, Button } from 'react-bootstrap';

const MediaDetailModal = ({
  show,
  handleClose,
  mediaDetail,
  mediaCaption,
  setMediaCaption,
  mediaTakenAt,
  setMediaTakenAt,
  mediaFrontFile,
  setMediaFrontFile,
  mediaRearFile,
  setMediaRearFile,
  members,
  mediaUploaderId,
  setMediaUploaderId,
  handleMediaCaptionUpdate,
  handleMediaTakenAtUpdate,
  handleMediaFilesUpdate,
  handleMediaUploaderUpdate,
  handleMediaDelete,
}) => {
  const toDateTimeLocal = (date) => {
    const d = new Date(date);
    const year = d.getFullYear();
    const month = (`0${d.getMonth() + 1}`).slice(-2);
    const day = (`0${d.getDate()}`).slice(-2);
    const hours = (`0${d.getHours()}`).slice(-2);
    const minutes = (`0${d.getMinutes()}`).slice(-2);
    return `${year}-${month}-${day}T${hours}:${minutes}`;
  };
  return (
    <Modal show={show} onHide={handleClose}>
      <Modal.Header closeButton><Modal.Title>미디어 상세</Modal.Title></Modal.Header>
      <Modal.Body>
        {mediaDetail && (
          <>
            <div style={{ display: 'flex', gap: '10px' }} className="mb-3">
              <img src={mediaDetail.storageUrl} alt="media" className="img-fluid" style={{ flex: 1, width: '50%', objectFit: 'cover' }} />
              {mediaDetail.frontStorageUrl && (
                <img src={mediaDetail.frontStorageUrl} alt="media front" className="img-fluid" style={{ flex: 1, width: '50%', objectFit: 'cover' }} />
              )}
            </div>
            <div className="mb-2 text-muted">업로더: {mediaDetail.uploadedBy?.nickname || '-'}</div>
            <div className="mb-2 text-muted">
              촬영: {mediaDetail.takenAt ? new Date(mediaDetail.takenAt).toLocaleString() : '-'}
            </div>
            <div className="mb-2 text-muted">
              {mediaDetail.cameraFacing ? `카메라: ${mediaDetail.cameraFacing}` : ''}
              {mediaDetail.orientation !== undefined ? ` / ORI ${mediaDetail.orientation}` : ''}
            </div>
            <Form.Group className="mb-3">
              <Form.Label>Upload date</Form.Label>
              <Form.Control
                type="datetime-local"
                value={mediaTakenAt ? toDateTimeLocal(mediaTakenAt) : ''}
                onChange={(e) => setMediaTakenAt(new Date(e.target.value))}
              />
            </Form.Group>
            <Form.Group className="mb-3">
              <Form.Label>사진 변경</Form.Label>
              <Form.Label className="text-muted" style={{ fontSize: '0.85rem' }}>정면(Front)</Form.Label>
              <Form.Control
                type="file"
                accept="image/*"
                onChange={(e) => setMediaFrontFile(e.target.files?.[0] || null)}
                className="mb-2"
              />
              <Form.Label className="text-muted" style={{ fontSize: '0.85rem' }}>후면(Rear)</Form.Label>
              <Form.Control
                type="file"
                accept="image/*"
                onChange={(e) => setMediaRearFile(e.target.files?.[0] || null)}
              />
              <div className="text-muted mt-1" style={{ fontSize: '0.85rem' }}>
                전면/후면 중 선택한 파일만 교체됩니다.
              </div>
              {(mediaFrontFile || mediaRearFile) && (
                <div className="text-muted mt-1" style={{ fontSize: '0.85rem' }}>
                  선택됨: {mediaFrontFile ? `전면 ${mediaFrontFile.name}` : ''}{mediaFrontFile && mediaRearFile ? ' / ' : ''}
                  {mediaRearFile ? `후면 ${mediaRearFile.name}` : ''}
                </div>
              )}
            </Form.Group>
            <Form.Group className="mb-3">
              <Form.Label>업로더 변경</Form.Label>
              <Form.Select
                value={mediaUploaderId || ''}
                onChange={(e) => setMediaUploaderId(e.target.value)}
              >
                <option value="">선택하세요</option>
                {(members || []).map((member) => (
                  <option key={member.userId} value={member.userId}>
                    {member.nickname} ({member.relation})
                  </option>
                ))}
              </Form.Select>
              <div className="text-muted mt-1" style={{ fontSize: '0.85rem' }}>
                선택한 멤버로 업로더가 변경됩니다.
              </div>
            </Form.Group>
            <Form.Group className="mb-3">
              <Form.Label>캡션</Form.Label>
              <Form.Control as="textarea" rows={2} value={mediaCaption} onChange={(e) => setMediaCaption(e.target.value)} />
            </Form.Group>
            <div className="d-flex gap-2 flex-wrap">
              <Button variant="outline-secondary" onClick={handleMediaTakenAtUpdate}>Update date</Button>
              <Button variant="outline-success" onClick={handleMediaFilesUpdate}>사진 변경</Button>
              <Button variant="outline-dark" onClick={handleMediaUploaderUpdate} disabled={!mediaUploaderId}>업로더 변경</Button>
              <Button variant="outline-primary" onClick={handleMediaCaptionUpdate}>캡션 저장</Button>
              <Button variant="outline-danger" onClick={handleMediaDelete}>삭제</Button>
            </div>
          </>
        )}
      </Modal.Body>
    </Modal>
  );
};

export default MediaDetailModal;
