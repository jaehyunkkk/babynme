import React, { useEffect, useState } from 'react';
import { Container, Button, Card, Row, Col, Form, Modal, Spinner, Alert } from 'react-bootstrap';
import { useAuth } from '../context/AuthContext';
import { getMyGroup, createGroup, joinByInviteCode } from '../api/group';
import { useNavigate } from 'react-router-dom';

const Dashboard = () => {
  const { user, logout } = useAuth();
  const [myGroup, setMyGroup] = useState(null);
  const [showCreate, setShowCreate] = useState(false);
  const [showJoin, setShowJoin] = useState(false);
  const [groupName, setGroupName] = useState('');
  const [relation, setRelation] = useState('MOTHER');
  const [inviteCode, setInviteCode] = useState('');
  const [joinRelation, setJoinRelation] = useState('MOTHER');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const fetchGroup = async () => {
    try {
      setLoading(true);
      const res = await getMyGroup();
      if (res.data && res.data.groupId) {
        setMyGroup(res.data);
      } else {
        setMyGroup(null);
      }
    } catch (err) {
      setMyGroup(null);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (user) {
      fetchGroup();
    } else {
      setLoading(false);
    }
  }, [user]);

  const handleCreate = async () => {
    setError('');
    try {
      const res = await createGroup(groupName, relation);
      setMyGroup(res.data);
      setShowCreate(false);
      navigate(`/group/${res.data.groupId}`);
    } catch (err) {
      setError('그룹 생성에 실패했습니다.');
    }
  };

  const handleJoin = async () => {
    setError('');
    try {
      const res = await joinByInviteCode(inviteCode, joinRelation);
      setMyGroup(res.data);
      setShowJoin(false);
      navigate(`/group/${res.data.groupId}`);
    } catch (err) {
      setError('그룹 참여에 실패했습니다. 초대 코드를 확인해주세요.');
    }
  };

  if (loading) {
    return (
      <Container className="d-flex justify-content-center align-items-center" style={{ minHeight: '100vh' }}>
        <Spinner animation="border" role="status" variant="primary">
          <span className="visually-hidden">Loading...</span>
        </Spinner>
      </Container>
    );
  }

  return (
    <Container className="py-5">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <h1 className="mb-0">안녕하세요, {user?.nickname}님</h1>
        <div className="d-flex gap-2">
          <Button variant="outline-secondary" onClick={() => navigate('/profile')}>프로필</Button>
          <Button variant="outline-danger" onClick={logout}>로그아웃</Button>
        </div>
      </div>

      {error && <Alert variant="danger" onClose={() => setError('')} dismissible>{error}</Alert>}

      {myGroup ? (
        <Row className="justify-content-center">
          <Col md={8}>
            <Card className="text-center shadow-sm p-4">
              <Card.Body>
                <h3 className="mb-3">내 그룹: {myGroup.groupName}</h3>
                <Card.Text>현재 그룹에 참여 중입니다.</Card.Text>
                <Button variant="primary" size="lg" onClick={() => navigate(`/group/${myGroup.groupId}`)}>
                  그룹 상세로 이동
                </Button>
              </Card.Body>
            </Card>
          </Col>
        </Row>
      ) : (
        <Row className="justify-content-center">
          <Col md={5} className="mb-3">
            <Card className="h-100 text-center shadow-sm p-3">
              <Card.Body>
                <Card.Title>새 그룹 만들기</Card.Title>
                <Card.Text>가족의 성장 기록을 위한 그룹을 생성하세요.</Card.Text>
                <Button variant="success" onClick={() => setShowCreate(true)}>그룹 생성</Button>
              </Card.Body>
            </Card>
          </Col>
          <Col md={5} className="mb-3">
            <Card className="h-100 text-center shadow-sm p-3">
              <Card.Body>
                <Card.Title>초대 코드로 참여</Card.Title>
                <Card.Text>가족이 공유한 초대 코드로 참여하세요.</Card.Text>
                <Button variant="info" onClick={() => setShowJoin(true)}>그룹 참여</Button>
              </Card.Body>
            </Card>
          </Col>
        </Row>
      )}

      <Modal show={showCreate} onHide={() => setShowCreate(false)}>
        <Modal.Header closeButton><Modal.Title>그룹 생성</Modal.Title></Modal.Header>
        <Modal.Body>
          <Form.Group className="mb-3">
            <Form.Label>그룹 이름</Form.Label>
            <Form.Control type="text" value={groupName} onChange={(e) => setGroupName(e.target.value)} />
          </Form.Group>
          <Form.Group>
            <Form.Label>내 관계</Form.Label>
            <Form.Select value={relation} onChange={(e) => setRelation(e.target.value)}>
              <option value="MOTHER">엄마</option>
              <option value="FATHER">아빠</option>
              <option value="GRANDMOTHER">할머니</option>
              <option value="GRANDFATHER">할아버지</option>
              <option value="OTHER">기타</option>
            </Form.Select>
          </Form.Group>
        </Modal.Body>
        <Modal.Footer>
          <Button variant="secondary" onClick={() => setShowCreate(false)}>취소</Button>
          <Button variant="primary" onClick={handleCreate}>생성</Button>
        </Modal.Footer>
      </Modal>

      <Modal show={showJoin} onHide={() => setShowJoin(false)}>
        <Modal.Header closeButton><Modal.Title>그룹 참여</Modal.Title></Modal.Header>
        <Modal.Body>
          <Form.Group className="mb-3">
            <Form.Label>초대 코드</Form.Label>
            <Form.Control type="text" value={inviteCode} onChange={(e) => setInviteCode(e.target.value)} />
          </Form.Group>
          <Form.Group>
            <Form.Label>내 관계</Form.Label>
            <Form.Select value={joinRelation} onChange={(e) => setJoinRelation(e.target.value)}>
              <option value="MOTHER">엄마</option>
              <option value="FATHER">아빠</option>
              <option value="GRANDMOTHER">할머니</option>
              <option value="GRANDFATHER">할아버지</option>
              <option value="OTHER">기타</option>
            </Form.Select>
          </Form.Group>
        </Modal.Body>
        <Modal.Footer>
          <Button variant="secondary" onClick={() => setShowJoin(false)}>취소</Button>
          <Button variant="primary" onClick={handleJoin}>참여</Button>
        </Modal.Footer>
      </Modal>
    </Container>
  );
};

export default Dashboard;
