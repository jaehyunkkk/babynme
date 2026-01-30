import React from 'react';
import { Modal, Form, Button } from 'react-bootstrap';

const MediaUploadModal = ({ show, handleClose, handleSubmit, setMediaFiles, caption, setCaption }) => {
  return (
    <Modal show={show} onHide={handleClose}>
      <Modal.Header closeButton><Modal.Title>미디어 업로드</Modal.Title></Modal.Header>
      <Modal.Body>
        <Form onSubmit={handleSubmit}>
          <Form.Group className="mb-3">
            <Form.Label>파일 선택 (여러 개 가능)</Form.Label>
            <Form.Control required type="file" multiple onChange={(e) => setMediaFiles(Array.from(e.target.files))} />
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