import React, { useEffect, useState } from 'react';
import { Container, Button, Card, Row, Col, Form, Modal, Spinner, Alert } from 'react-bootstrap';
import { useAuth } from '../context/AuthContext';
import { getMyGroup, createGroup, joinByInviteCode } from '../api/group';
import { useNavigate } from 'react-router-dom';

const Dashboard = () => {
  const { user, logout } = useAuth();
  const [myGroup, setMyGroup] = useState(null); // 그룹 정보 저장
  const [showCreate, setShowCreate] = useState(false);
  const [showJoin, setShowJoin] = useState(false);
  const [groupName, setGroupName] = useState('');
  const [inviteCode, setInviteCode] = useState('');
  const [relation, setRelation] = useState('MOTHER');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const fetchGroup = async () => {
    console.log("Fetching group for user:", user);
    try {
      setLoading(true);
      const res = await getMyGroup();
      console.log("Get group response:", res);
      if (res.data && res.data.groupId) {
        console.log("Group found:", res.data);
        setMyGroup(res.data);
      } else {
        console.log("Group data empty");
        setMyGroup(null);
      }
    } catch (err) {
      console.error("Failed to fetch group:", err);
      // If error is 500 and message is "User not joined group", treat as no group
      setMyGroup(null);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    if (user) {
      fetchGroup();
    } else {
      // Should be handled by PrivateRoute, but for safety
      setLoading(false);
    }
  }, [user]);

  const handleCreate = async () => {
    try {
      const res = await createGroup(groupName);
      setMyGroup(res.data); // 생성 후 그룹 정보 설정
      setShowCreate(false);
      navigate(`/group/${res.data.groupId}`);
    } catch (err) {
      setError('그룹 생성 실패: ' + (err.response?.data?.message || err.message));
    }
  };

  const handleJoin = async () => {
    try {
      const res = await joinByInviteCode(inviteCode, relation);
      setMyGroup(res.data); // 참여 후 그룹 정보 설정
      setShowJoin(false);
      navigate(`/group/${res.data.groupId}`);
    } catch (err) {
      setError('그룹 참여 실패: 초대 코드를 확인하세요.');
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
        <h1>안녕하세요, {user?.nickname}님!</h1>
        <Button variant="outline-danger" onClick={logout}>로그아웃</Button>
      </div>

      {error && <Alert variant="danger" onClose={() => setError('')} dismissible>{error}</Alert>}

      {myGroup ? (
        // 그룹이 있는 경우: 내 그룹으로 이동 버튼만 표시
        <Row className="justify-content-center">
          <Col md={8}>
            <Card className="text-center shadow-sm p-4">
              <Card.Body>
                <h3 className="mb-3">내 그룹: {myGroup.groupName}</h3>
                <Card.Text>이미 가입된 그룹이 있습니다.</Card.Text>
                <Button variant="primary" size="lg" onClick={() => navigate(`/group/${myGroup.groupId}`)}>
                  내 그룹으로 이동하기
                </Button>
              </Card.Body>
            </Card>
          </Col>
        </Row>
      ) : (
        // 그룹이 없는 경우: 생성 및 참여 버튼 표시
        <Row className="justify-content-center">
          <Col md={5} className="mb-3">
            <Card className="h-100 text-center shadow-sm p-3">
              <Card.Body>
                <Card.Title>새로운 그룹 만들기</Card.Title>
                <Card.Text>아이의 성장을 함께 기록할 그룹을 만드세요.</Card.Text>
                <Button variant="success" onClick={() => setShowCreate(true)}>그룹 생성</Button>
              </Card.Body>
            </Card>
          </Col>
          <Col md={5} className="mb-3">
            <Card className="h-100 text-center shadow-sm p-3">
              <Card.Body>
                <Card.Title>초대 코드로 참여하기</Card.Title>
                <Card.Text>다른 가족이 만든 그룹에 참여하세요.</Card.Text>
                <Button variant="info" onClick={() => setShowJoin(true)}>그룹 참여</Button>
              </Card.Body>
            </Card>
          </Col>
        </Row>
      )}

      {/* Create Group Modal */}
      <Modal show={showCreate} onHide={() => setShowCreate(false)}>
        <Modal.Header closeButton><Modal.Title>그룹 생성</Modal.Title></Modal.Header>
        <Modal.Body>
          <Form.Group>
            <Form.Label>그룹 이름</Form.Label>
            <Form.Control type="text" value={groupName} onChange={(e) => setGroupName(e.target.value)} placeholder="예: 우리집 아기방" />
          </Form.Group>
        </Modal.Body>
        <Modal.Footer>
          <Button variant="secondary" onClick={() => setShowCreate(false)}>취소</Button>
          <Button variant="primary" onClick={handleCreate}>생성</Button>
        </Modal.Footer>
      </Modal>

      {/* Join Group Modal */}
      <Modal show={showJoin} onHide={() => setShowJoin(false)}>
        <Modal.Header closeButton><Modal.Title>그룹 참여</Modal.Title></Modal.Header>
        <Modal.Body>
          <Form.Group className="mb-3">
            <Form.Label>초대 코드</Form.Label>
            <Form.Control type="text" value={inviteCode} onChange={(e) => setInviteCode(e.target.value)} />
          </Form.Group>
          <Form.Group>
            <Form.Label>관계</Form.Label>
            <Form.Select value={relation} onChange={(e) => setRelation(e.target.value)}>
              <option value="MOTHER">엄마</option>
              <option value="FATHER">아빠</option>
              <option value="GRANDMOTHER">할머니</option>
              <option value="GRANDFATHER">할아버지</option>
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
