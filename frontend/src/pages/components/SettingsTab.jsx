import React from 'react';
import { Row, Col, Card, Button } from 'react-bootstrap';

const SettingsTab = ({ setShowGroupEditModal, handleGroupLeave }) => {
  return (
    <Row>
      <Col md={6} className="mb-3">
        <Card className="shadow-sm">
          <Card.Body>
            <Card.Title>그룹 정보 수정</Card.Title>
            <Button variant="outline-primary" onClick={() => setShowGroupEditModal(true)}>수정하기</Button>
          </Card.Body>
        </Card>
      </Col>
      <Col md={6} className="mb-3">
        <Card className="shadow-sm border-danger">
          <Card.Body className="d-flex justify-content-between align-items-center">
            <div>
              <div className="fw-bold text-danger">그룹 탈퇴</div>
              <div className="text-muted">그룹에서 나가게 됩니다.</div>
            </div>
            <Button variant="outline-danger" onClick={handleGroupLeave}>탈퇴</Button>
          </Card.Body>
        </Card>
      </Col>
    </Row>
  );
};

export default SettingsTab;