import React, { useEffect, useState } from 'react';
import { Container, Row, Col, Card, Button, Modal, Form, Nav, Tab, Badge } from 'react-bootstrap';
import { useParams, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getBabies, createBaby, deleteBaby, getBabyPhotos } from '../api/baby';
import { getAlbums, uploadMediaBatch } from '../api/media';
import { getInviteCodes, getGroupMembers } from '../api/group';

const GroupDetail = () => {
  const { groupId } = useParams();
  const navigate = useNavigate();
  const { logout } = useAuth();
  const [babies, setBabies] = useState([]);
  const [albums, setAlbums] = useState([]);
  const [members, setMembers] = useState([]);
  const [inviteCodes, setInviteCodes] = useState(null);
  
  // Modals state
  const [showBabyModal, setShowBabyModal] = useState(false);
  const [showMediaModal, setShowMediaModal] = useState(false);
  const [showInviteModal, setShowInviteModal] = useState(false);
  const [showBabyPhotosModal, setShowBabyPhotosModal] = useState(false); // New

  // Form states
  const [babyForm, setBabyForm] = useState({ babyName: '', birthDate: '', gender: 'M' });
  const [babyPhoto, setBabyPhoto] = useState(null);
  const [mediaFiles, setMediaFiles] = useState([]);
  const [fileCaptions, setFileCaptions] = useState({});

  // Selected Baby state
  const [selectedBaby, setSelectedBaby] = useState(null); // New
  const [babyPhotos, setBabyPhotos] = useState([]); // New

  const fetchData = async () => {
    try {
      console.log('Fetching group details for:', groupId);
      const [babiesRes, albumsRes, membersRes, inviteRes] = await Promise.all([
        getBabies(groupId),
        getAlbums(groupId),
        getGroupMembers(groupId),
        getInviteCodes(groupId)
      ]);
      setBabies(babiesRes.data.babies || []);
      setAlbums(albumsRes.data.items || []);
      setMembers(membersRes.data.members || []);
      setInviteCodes(inviteRes.data);
    } catch (err) {
      console.error('Failed to fetch group details:', err);
    }
  };

  useEffect(() => {
    fetchData();
  }, [groupId]);

  const handleBabySubmit = async (e) => {
    e.preventDefault();
    const data = new FormData();
    data.append('data', new Blob([JSON.stringify(babyForm)], { type: 'application/json' }));
    if (babyPhoto) data.append('baby_picture', babyPhoto);

    try {
      await createBaby(groupId, data);
      setShowBabyModal(false);
      fetchData();
    } catch (err) {
      alert('아기 등록 실패');
    }
  };

  const handleMediaFileChange = (e) => {
    const files = Array.from(e.target.files);
    setMediaFiles(files);
    const newCaptions = {};
    files.forEach(file => {
      newCaptions[file.name] = '';
    });
    setFileCaptions(newCaptions);
  };

  const handleCaptionChange = (fileName, value) => {
    setFileCaptions(prevCaptions => ({
      ...prevCaptions,
      [fileName]: value
    }));
  };

  const handleMediaSubmit = async (e) => {
    e.preventDefault();
    const data = new FormData();
    
    const items = mediaFiles.map(file => ({
      mediaType: 'PHOTO',
      caption: fileCaptions[file.name] || '',
      takenAt: new Date().toISOString(),
      files: {
        front: { clientFileKey: file.name },
        rear: null
      }
    }));

    data.append('items', JSON.stringify(items));
    mediaFiles.forEach(file => {
      data.append('files', file);
    });

    try {
      await uploadMediaBatch(groupId, data);
      setShowMediaModal(false);
      setMediaFiles([]);
      setFileCaptions({});
      fetchData();
    } catch (err) {
      alert('미디어 업로드 실패');
    }
  };

  const handleLogout = () => {
      logout();
      navigate('/login');
  };

  const handleBabyClick = async (baby) => {
    try {
      setSelectedBaby(baby);
      const res = await getBabyPhotos(groupId, baby.babyId);
      setBabyPhotos(res.data.medias || []); // Corrected key
      setShowBabyPhotosModal(true);
    } catch (err) {
      console.error('Failed to fetch baby photos:', err);
      alert('아기 사진을 불러오는데 실패했습니다.');
    }
  };

  return (
    <Container className="py-4">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <h2 className="mb-0">그룹 관리</h2>
        <div>
            <Button variant="info" className="me-2" onClick={() => setShowInviteModal(true)}>초대 코드</Button>
            <Button variant="outline-danger" onClick={handleLogout}>로그아웃</Button>
        </div>
      </div>

      <Tab.Container defaultActiveKey="babies">
        <Nav variant="pills" className="mb-4 justify-content-center">
          <Nav.Item><Nav.Link eventKey="babies">아기 목록</Nav.Link></Nav.Item>
          <Nav.Item><Nav.Link eventKey="media">앨범</Nav.Link></Nav.Item>
          <Nav.Item><Nav.Link eventKey="members">멤버</Nav.Link></Nav.Item>
        </Nav>

        <Tab.Content>
          <Tab.Pane eventKey="babies">
            <div className="d-flex justify-content-end mb-3">
              <Button variant="primary" onClick={() => setShowBabyModal(true)}>아기 추가</Button>
            </div>
            <Row>
              {babies.map(baby => (
                <Col key={baby.babyId} md={4} className="mb-3">
                  <Card className="shadow-sm border-0 text-center p-3 h-100" onClick={() => handleBabyClick(baby)} style={{ cursor: 'pointer' }}>
                    <div className="mx-auto mb-3" style={{ width: '100px', height: '100px', overflow: 'hidden', borderRadius: '50%' }}>
                      <img src={baby.pictureUrl || 'https://via.placeholder.com/100'} alt={baby.babyName} style={{ width: '100%', height: '100%', objectFit: 'cover' }} />
                    </div>
                    <Card.Body>
                      <Card.Title>{baby.babyName}</Card.Title>
                      <Card.Text className="text-muted">
                        {baby.birthDate} ({baby.gender === 'M' ? '남아' : '여아'})
                      </Card.Text>
                      <Button variant="outline-danger" size="sm" onClick={async (e) => {
                        e.stopPropagation(); // Prevent card click
                        if (window.confirm('삭제하시겠습니까?')) {
                          await deleteBaby(groupId, baby.babyId);
                          fetchData();
                        }
                      }}>삭제</Button>
                    </Card.Body>
                  </Card>
                </Col>
              ))}
            </Row>
          </Tab.Pane>

          <Tab.Pane eventKey="media">
            <div className="d-flex justify-content-end mb-3">
              <Button variant="success" onClick={() => setShowMediaModal(true)}>미디어 업로드</Button>
            </div>
            <Row>
              {albums.map(media => (
                <Col key={media.mediaId} xs={6} md={3} className="mb-3">
                  <Card className="h-100 border-0 shadow-sm overflow-hidden">
                    <img src={media.thumbUrl || media.storageUrl} alt="media" style={{ height: '150px', objectFit: 'cover' }} />
                    <Card.Body className="p-2">
                      <small className="text-muted d-block">{new Date(media.takenAt).toLocaleDateString()}</small>
                      <p className="small mb-0 text-truncate">{media.caption}</p>
                    </Card.Body>
                  </Card>
                </Col>
              ))}
            </Row>
          </Tab.Pane>

          <Tab.Pane eventKey="members">
            <Card className="shadow-sm border-0">
              <Card.Body>
                <ul className="list-unstyled mb-0">
                  {members.map(member => (
                    <li key={member.userId} className="d-flex justify-content-between align-items-center p-3 border-bottom last-child-border-0">
                      <div className="d-flex align-items-center">
                        <img src={member.profileImageUrl || 'https://via.placeholder.com/40'} alt="p" className="rounded-circle me-3" style={{ width: '40px', height: '40px', objectFit: 'cover' }} />
                        <div>
                          <strong>{member.nickname}</strong>
                          <div className="text-muted small">{member.relation}</div>
                        </div>
                      </div>
                      <Badge bg={member.role === 'OWNER' ? 'danger' : 'secondary'}>{member.role}</Badge>
                    </li>
                  ))}
                </ul>
              </Card.Body>
            </Card>
          </Tab.Pane>
        </Tab.Content>
      </Tab.Container>

      {/* Baby Create Modal */}
      <Modal show={showBabyModal} onHide={() => setShowBabyModal(false)}>
        <Modal.Header closeButton><Modal.Title>아기 등록</Modal.Title></Modal.Header>
        <Modal.Body>
          <Form onSubmit={handleBabySubmit}>
            <Form.Group className="mb-3">
              <Form.Label>이름</Form.Label>
              <Form.Control required type="text" onChange={e => setBabyForm({...babyForm, babyName: e.target.value})} />
            </Form.Group>
            <Form.Group className="mb-3">
              <Form.Label>생일</Form.Label>
              <Form.Control required type="date" onChange={e => setBabyForm({...babyForm, birthDate: e.target.value})} />
            </Form.Group>
            <Form.Group className="mb-3">
              <Form.Label>성별</Form.Label>
              <Form.Select onChange={e => setBabyForm({...babyForm, gender: e.target.value})}>
                <option value="M">남아</option>
                <option value="F">여아</option>
              </Form.Select>
            </Form.Group>
            <Form.Group className="mb-3">
              <Form.Label>사진</Form.Label>
              <Form.Control type="file" onChange={e => setBabyPhoto(e.target.files[0])} />
            </Form.Group>
            <Button variant="primary" type="submit" className="w-100">등록하기</Button>
          </Form>
        </Modal.Body>
      </Modal>

      {/* Media Upload Modal */}
      <Modal show={showMediaModal} onHide={() => setShowMediaModal(false)}>
        <Modal.Header closeButton><Modal.Title>미디어 업로드</Modal.Title></Modal.Header>
        <Modal.Body>
          <Form onSubmit={handleMediaSubmit}>
            <Form.Group className="mb-3">
              <Form.Label>파일 선택 (여러 장 가능)</Form.Label>
              <Form.Control required type="file" multiple onChange={handleMediaFileChange} />
            </Form.Group>
            
            {mediaFiles.length > 0 && (
                <div className="mb-3">
                    <Form.Label>사진별 설명</Form.Label>
                    {mediaFiles.map((file) => (
                        <Form.Group key={file.name} className="mb-2">
                            <Form.Label className="small mb-1">{file.name}</Form.Label>
                            <Form.Control
                                as="textarea"
                                rows={1}
                                value={fileCaptions[file.name] || ''}
                                onChange={(e) => handleCaptionChange(file.name, e.target.value)}
                            />
                        </Form.Group>
                    ))}
                </div>
            )}

            <Button variant="success" type="submit" className="w-100">업로드</Button>
          </Form>
        </Modal.Body>
      </Modal>

      {/* Invite Code Modal */}
      <Modal show={showInviteModal} onHide={() => setShowInviteModal(false)}>
        <Modal.Header closeButton><Modal.Title>그룹 초대 코드</Modal.Title></Modal.Header>
        <Modal.Body>
          {inviteCodes && (
            <>
              <div className="mb-3 p-3 bg-light rounded">
                <label className="text-muted small d-block">멤버용 초대 코드</label>
                <div className="d-flex justify-content-between align-items-center">
                  <code className="h5 mb-0 text-primary">{inviteCodes.inviteCodeMember}</code>
                  <Button size="sm" variant="outline-primary" onClick={() => {
                    navigator.clipboard.writeText(inviteCodes.inviteCodeMember);
                    alert('복사되었습니다.');
                  }}>복사</Button>
                </div>
              </div>
              <div className="p-3 bg-light rounded">
                <label className="text-muted small d-block">뷰어용 초대 코드</label>
                <div className="d-flex justify-content-between align-items-center">
                  <code className="h5 mb-0 text-secondary">{inviteCodes.inviteCodeViewer}</code>
                  <Button size="sm" variant="outline-secondary" onClick={() => {
                    navigator.clipboard.writeText(inviteCodes.inviteCodeViewer);
                    alert('복사되었습니다.');
                  }}>복사</Button>
                </div>
              </div>
            </>
          )}
        </Modal.Body>
      </Modal>

      {/* Baby Photos Modal */}
      <Modal show={showBabyPhotosModal} onHide={() => setShowBabyPhotosModal(false)} size="lg">
        <Modal.Header closeButton>
          <Modal.Title>{selectedBaby ? `${selectedBaby.babyName}의 사진` : '아기 사진'}</Modal.Title>
        </Modal.Header>
        <Modal.Body>
          {babyPhotos.length > 0 ? (
            <Row>
              {babyPhotos.map(photo => (
                <Col key={photo.mediaId} xs={6} md={4} className="mb-3">
                  <Card className="h-100 border-0 shadow-sm">
                    <img 
                      src={photo.thumbUrl || photo.storageUrl} 
                      alt="baby photo" 
                      style={{ height: '150px', objectFit: 'cover' }} 
                    />
                    <Card.Body className="p-2">
                        <small className="text-muted">{new Date(photo.takenAt).toLocaleDateString()}</small>
                    </Card.Body>
                  </Card>
                </Col>
              ))}
            </Row>
          ) : (
            <p className="text-center text-muted">등록된 사진이 없습니다.</p>
          )}
        </Modal.Body>
      </Modal>
    </Container>
  );
};

export default GroupDetail;