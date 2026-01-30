import React from 'react';
import { Row, Col, Card, Button } from 'react-bootstrap';
import { deleteBaby } from '../../api/baby';

const BabyTab = ({ babies, groupId, fetchData, showBabyModal, setEditingBaby, setBabyForm, setShowBabyEditModal, handleBabyPhotosOpen }) => {
  const handleBabyDelete = async (babyId) => {
    if (window.confirm('삭제하시겠습니까?')) {
      await deleteBaby(groupId, babyId);
      fetchData();
    }
  };

  return (
    <>
      <div className="d-flex justify-content-end mb-3">
        <Button variant="primary" onClick={() => showBabyModal(true)}>아기 등록</Button>
      </div>
      <Row>
        {babies.map((baby) => (
          <Col key={baby.babyId} md={4} className="mb-3">
            <Card className="shadow-sm border-0 text-center p-3 h-100">
              <div className="mx-auto mb-3" style={{ width: '100px', height: '100px', overflow: 'hidden', borderRadius: '50%' }}>
                <img src={baby.pictureUrl || 'https://via.placeholder.com/100'} alt={baby.babyName} style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
              </div>
              <Card.Body>
                <Card.Title>{baby.babyName}</Card.Title>
                <Card.Text className="text-muted">
                  {baby.birthDate} ({baby.gender === 'M' ? '남아' : '여아'})
                </Card.Text>
                <div className="d-flex justify-content-center gap-2">
                  <Button variant="outline-primary" size="sm" onClick={() => {
                    setEditingBaby(baby);
                    setBabyForm({ babyName: baby.babyName, birthDate: baby.birthDate, gender: baby.gender });
                    setShowBabyEditModal(true);
                  }}>수정</Button>
                  <Button variant="outline-secondary" size="sm" onClick={() => handleBabyPhotosOpen(baby)}>사진</Button>
                  <Button variant="outline-danger" size="sm" onClick={() => handleBabyDelete(baby.babyId)}>삭제</Button>
                </div>
              </Card.Body>
            </Card>
          </Col>
        ))}
      </Row>
    </>
  );
};

export default BabyTab;