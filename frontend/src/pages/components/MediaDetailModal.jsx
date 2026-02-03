import React from 'react';
import { Modal, Form, Button } from 'react-bootstrap';

const MediaDetailModal = ({ show, handleClose, mediaDetail, mediaCaption, setMediaCaption, handleMediaCaptionUpdate, handleMediaDelete }) => {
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
              <Form.Label>캡션</Form.Label>
              <Form.Control as="textarea" rows={2} value={mediaCaption} onChange={(e) => setMediaCaption(e.target.value)} />
            </Form.Group>
            <div className="d-flex justify-content-between">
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