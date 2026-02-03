import React from 'react';
import { Modal, Form, Button } from 'react-bootstrap';

const MediaUploadModal = ({ show, handleClose, handleSubmit, frontFile, setFrontFile, rearFile, setRearFile, caption, setCaption, takenAt, setTakenAt }) => {
  // Helper to format date to YYYY-MM-DDTHH:mm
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
      <Modal.Header closeButton><Modal.Title>미디어 업로드</Modal.Title></Modal.Header>
      <Modal.Body>
        <Form onSubmit={handleSubmit}>
          <Form.Group className="mb-3">
            <Form.Label>전면 카메라 사진</Form.Label>
            <Form.Control type="file" onChange={(e) => setFrontFile(e.target.files[0])} />
          </Form.Group>
          <Form.Group className="mb-3">
            <Form.Label>후면 카메라 사진</Form.Label>
            <Form.Control type="file" onChange={(e) => setRearFile(e.target.files[0])} />
          </Form.Group>
          <Form.Group className="mb-3">
            <Form.Label>촬영 일시</Form.Label>
            <Form.Control
              type="datetime-local"
              value={toDateTimeLocal(takenAt)}
              onChange={(e) => setTakenAt(new Date(e.target.value))}
            />
          </Form.Group>
          <Form.Group className="mb-3">
            <Form.Label>캡션</Form.Label>
            <Form.Control as="textarea" rows={2} value={caption} onChange={(e) => setCaption(e.target.value)} />
          </Form.Group>
          <Button variant="success" type="submit" className="w-100">업로드</Button>
        </Form>
      </Modal.Body>
    </Modal>
  );
};

export default MediaUploadModal;