import React, { useState } from 'react';
import { Container, Card, Form, Button, Alert, Row, Col } from 'react-bootstrap';
import { useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { updateMe, changePassword, deleteMe } from '../api/user';

const ProfilePage = () => {
  const { user, setUser, logout } = useAuth();
  const navigate = useNavigate();
  const [nickname, setNickname] = useState(user?.nickname || '');
  const [profileImage, setProfileImage] = useState(null);
  const [currentPassword, setCurrentPassword] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [newPasswordConfirm, setNewPasswordConfirm] = useState('');
  const [error, setError] = useState('');
  const [success, setSuccess] = useState('');

  const handleProfileSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      const data = new FormData();
      data.append('data', new Blob([JSON.stringify({ nickname })], { type: 'application/json' }));
      if (profileImage) {
        data.append('profile_image', profileImage);
      }
      const res = await updateMe(data);
      setUser(res.data);
      setSuccess('프로필이 업데이트되었습니다.');
    } catch (err) {
      setError('프로필 업데이트에 실패했습니다.');
    }
  };

  const handlePasswordSubmit = async (e) => {
    e.preventDefault();
    setError('');
    setSuccess('');
    try {
      await changePassword(currentPassword, newPassword, newPasswordConfirm);
      setCurrentPassword('');
      setNewPassword('');
      setNewPasswordConfirm('');
      setSuccess('비밀번호가 변경되었습니다.');
    } catch (err) {
      setError('비밀번호 변경에 실패했습니다.');
    }
  };

  const handleDelete = async () => {
    if (!window.confirm('정말로 회원탈퇴 하시겠습니까?')) return;
    try {
      await deleteMe();
      await logout();
      navigate('/login');
    } catch (err) {
      setError('회원탈퇴에 실패했습니다.');
    }
  };

  return (
    <Container className="py-4">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <h2 className="mb-0">내 프로필</h2>
        <Button variant="outline-secondary" onClick={() => navigate(-1)}>뒤로</Button>
      </div>

      {error && <Alert variant="danger" onClose={() => setError('')} dismissible>{error}</Alert>}
      {success && <Alert variant="success" onClose={() => setSuccess('')} dismissible>{success}</Alert>}

      <Row>
        <Col md={6} className="mb-3">
          <Card className="shadow-sm">
            <Card.Body>
              <Card.Title className="mb-3">프로필 수정</Card.Title>
              <Form onSubmit={handleProfileSubmit}>
                <Form.Group className="mb-3">
                  <Form.Label>이메일</Form.Label>
                  <Form.Control value={user?.email || ''} disabled />
                </Form.Group>
                <Form.Group className="mb-3">
                  <Form.Label>닉네임</Form.Label>
                  <Form.Control value={nickname} onChange={(e) => setNickname(e.target.value)} />
                </Form.Group>
                <Form.Group className="mb-3">
                  <Form.Label>프로필 이미지</Form.Label>
                  <Form.Control type="file" onChange={(e) => setProfileImage(e.target.files[0])} />
                </Form.Group>
                <Button type="submit" variant="primary">저장</Button>
              </Form>
            </Card.Body>
          </Card>
        </Col>
        <Col md={6} className="mb-3">
          <Card className="shadow-sm">
            <Card.Body>
              <Card.Title className="mb-3">비밀번호 변경</Card.Title>
              <Form onSubmit={handlePasswordSubmit}>
                <Form.Group className="mb-3">
                  <Form.Label>현재 비밀번호</Form.Label>
                  <Form.Control type="password" value={currentPassword} onChange={(e) => setCurrentPassword(e.target.value)} />
                </Form.Group>
                <Form.Group className="mb-3">
                  <Form.Label>새 비밀번호</Form.Label>
                  <Form.Control type="password" value={newPassword} onChange={(e) => setNewPassword(e.target.value)} />
                </Form.Group>
                <Form.Group className="mb-3">
                  <Form.Label>새 비밀번호 확인</Form.Label>
                  <Form.Control type="password" value={newPasswordConfirm} onChange={(e) => setNewPasswordConfirm(e.target.value)} />
                </Form.Group>
                <Button type="submit" variant="warning">변경</Button>
              </Form>
            </Card.Body>
          </Card>
        </Col>
      </Row>

      <Card className="shadow-sm border-danger">
        <Card.Body className="d-flex justify-content-between align-items-center">
          <div>
            <div className="fw-bold text-danger">회원탈퇴</div>
            <div className="text-muted">모든 데이터가 비활성화됩니다.</div>
          </div>
          <Button variant="outline-danger" onClick={handleDelete}>탈퇴하기</Button>
        </Card.Body>
      </Card>
    </Container>
  );
};

export default ProfilePage;
