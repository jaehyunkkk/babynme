import React from 'react';
import { Modal, Form, Button } from 'react-bootstrap';

const GroupEditModal = ({ show, handleClose, groupName, setGroupName, groupRelation, setGroupRelation, handleGroupUpdate }) => {
  return (
    <Modal show={show} onHide={handleClose}>
      <Modal.Header closeButton><Modal.Title>그룹 정보 수정</Modal.Title></Modal.Header>
      <Modal.Body>
        <Form.Group className="mb-3">
          <Form.Label>그룹 이름</Form.Label>
          <Form.Control type="text" value={groupName} onChange={(e) => setGroupName(e.target.value)} />
        </Form.Group>
        <Form.Group>
          <Form.Label>내 관계</Form.Label>
          <Form.Select value={groupRelation} onChange={(e) => setGroupRelation(e.target.value)}>
            <option value="MOTHER">엄마</option>
            <option value="FATHER">아빠</option>
            <option value="GRANDMOTHER">할머니</option>
            <option value="GRANDFATHER">할아버지</option>
            <option value="OTHER">기타</option>
          </Form.Select>
        </Form.Group>
      </Modal.Body>
      <Modal.Footer>
        <Button variant="secondary" onClick={handleClose}>취소</Button>
        <Button variant="primary" onClick={handleGroupUpdate}>저장</Button>
      </Modal.Footer>
    </Modal>
  );
};

export default GroupEditModal;