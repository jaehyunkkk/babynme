import React from 'react';
import { Modal, Row, Col, Card, Button } from 'react-bootstrap';

const BabyPhotosModal = ({ show, handleClose, babyPhotos, openMediaDetail, babyPhotosCursor, handleBabyPhotosMore }) => {
  return (
    <Modal show={show} onHide={handleClose} size="lg">
      <Modal.Header closeButton><Modal.Title>아기 사진 목록</Modal.Title></Modal.Header>
      <Modal.Body>
        <Row>
          {babyPhotos.map((media) => (
            <Col key={media.mediaId} xs={6} md={4} className="mb-3">
              <Card className="h-100 border-0 shadow-sm overflow-hidden" onClick={() => openMediaDetail(media.mediaId)}>
                <img src={media.thumbUrl || media.storageUrl} alt="media" style={{ height: '120px', objectFit: 'cover' }} />
                <Card.Body className="p-2">
                  <small className="text-muted d-block">{new Date(media.takenAt).toLocaleDateString()}</small>
                  <p className="small mb-0 text-truncate">{media.caption}</p>
                </Card.Body>
              </Card>
            </Col>
          ))}
        </Row>
        {babyPhotosCursor && (
          <div className="text-center">
            <Button variant="outline-secondary" onClick={handleBabyPhotosMore}>더 보기</Button>
          </div>
        )}
      </Modal.Body>
    </Modal>
  );
};

export default BabyPhotosModal;