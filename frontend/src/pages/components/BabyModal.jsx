import React from 'react';
import { Modal, Form, Button } from 'react-bootstrap';

const BabyModal = ({ show, handleClose, handleSubmit, babyForm, setBabyForm, setBabyPhoto, isEditMode }) => {
  return (
    <Modal show={show} onHide={handleClose}>
      <Modal.Header closeButton>
        <Modal.Title>{isEditMode ? '아기 정보 수정' : '아기 등록'}</Modal.Title>
      </Modal.Header>
      <Modal.Body>
        <Form onSubmit={handleSubmit}>
          <Form.Group className="mb-3">
            <Form.Label>이름</Form.Label>
            <Form.Control required type="text" value={babyForm.babyName} onChange={(e) => setBabyForm({ ...babyForm, babyName: e.target.value })} />
          </Form.Group>
          <Form.Group className="mb-3">
            <Form.Label>생일</Form.Label>
            <Form.Control required type="date" value={babyForm.birthDate} onChange={(e) => setBabyForm({ ...babyForm, birthDate: e.target.value })} />
          </Form.Group>
          <Form.Group className="mb-3">
            <Form.Label>성별</Form.Label>
            <Form.Select value={babyForm.gender} onChange={(e) => setBabyForm({ ...babyForm, gender: e.target.value })}>
              <option value="M">남아</option>
              <option value="F">여아</option>
            </Form.Select>
          </Form.Group>
          <Form.Group className="mb-3">
            <Form.Label>사진</Form.Label>
            <Form.Control type="file" onChange={(e) => setBabyPhoto(e.target.files[0])} />
          </Form.Group>
          <Button variant="primary" type="submit" className="w-100">
            {isEditMode ? '수정하기' : '등록하기'}
          </Button>
        </Form>
      </Modal.Body>
    </Modal>
  );
};

export default BabyModal;