import React, { useEffect, useState } from 'react';
import { Container, Row, Col, Card, Button, Modal, Form, Nav, Tab, Badge, Alert } from 'react-bootstrap';
import { useParams, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getBabies, createBaby, updateBaby, deleteBaby, getBabyPhotos } from '../api/baby';
import { getAlbums, uploadMediaBatch, getMediaDetail, updateCaption, deleteMedia } from '../api/media';
import { getInviteCodes, refreshInviteCodes, getGroupMembers, updateGroup, leaveGroup, getMyGroup } from '../api/group';
import { getCollections, getCollectionMedia } from '../api/collections';
import { runTagClustering } from '../api/batch';

const GroupDetail = () => {
  const { groupId } = useParams();
  const navigate = useNavigate();
  const { logout } = useAuth();
  const [groupInfo, setGroupInfo] = useState(null);
  const [babies, setBabies] = useState([]);
  const [albums, setAlbums] = useState([]);
  const [albumsMode, setAlbumsMode] = useState('latest'); // latest | date
  const [members, setMembers] = useState([]);
  const [inviteCodes, setInviteCodes] = useState(null);
  const [collections, setCollections] = useState([]);
  const [collectionType, setCollectionType] = useState('TAG');
  const [collectionLimit, setCollectionLimit] = useState(20);
  const [collectionMedia, setCollectionMedia] = useState([]);
  const [collectionNextCursor, setCollectionNextCursor] = useState(null);
  const [selectedKeyword, setSelectedKeyword] = useState(null);
  const [isClustering, setIsClustering] = useState(false);
  const [albumsCursor, setAlbumsCursor] = useState('');
  const [albumsNextCursor, setAlbumsNextCursor] = useState('');
  const [albumsStartDate, setAlbumsStartDate] = useState('');
  const [albumsEndDate, setAlbumsEndDate] = useState('');
  const [alert, setAlert] = useState('');

  const [showBabyModal, setShowBabyModal] = useState(false);
  const [showBabyEditModal, setShowBabyEditModal] = useState(false);
  const [showBabyPhotosModal, setShowBabyPhotosModal] = useState(false);
  const [showMediaModal, setShowMediaModal] = useState(false);
  const [showMediaDetailModal, setShowMediaDetailModal] = useState(false);
  const [showInviteModal, setShowInviteModal] = useState(false);
  const [showGroupEditModal, setShowGroupEditModal] = useState(false);

  const [babyForm, setBabyForm] = useState({ babyName: '', birthDate: '', gender: 'M' });
  const [babyPhoto, setBabyPhoto] = useState(null);
  const [editingBaby, setEditingBaby] = useState(null);
  const [babyPhotos, setBabyPhotos] = useState([]);
  const [babyPhotosCursor, setBabyPhotosCursor] = useState(null);

  const [mediaFiles, setMediaFiles] = useState([]);
  const [caption, setCaption] = useState('');
  const [mediaDetail, setMediaDetail] = useState(null);
  const [mediaCaption, setMediaCaption] = useState('');

  const [groupName, setGroupName] = useState('');
  const [groupRelation, setGroupRelation] = useState('MOTHER');

  const fetchData = async () => {
    try {
      const [babiesRes, albumsRes, membersRes, inviteRes, groupRes] = await Promise.all([
        getBabies(groupId),
        getAlbums(groupId, buildAlbumParams()),
        getGroupMembers(groupId),
        getInviteCodes(groupId),
        getMyGroup(),
      ]);

      setBabies(babiesRes.data.babies || []);
      setAlbums(albumsRes.data.medias || albumsRes.data.items || []);
      setAlbumsNextCursor(albumsRes.data.nextCursor || '');
      setMembers(membersRes.data.groupMembers || []);
      setInviteCodes(inviteRes.data);
      if (groupRes.data && groupRes.data.groupId === groupId) {
        setGroupInfo(groupRes.data);
        setGroupName(groupRes.data.groupName || '');
        setGroupRelation(groupRes.data.relation || 'MOTHER');
      }
    } catch (err) {
      setAlert('그룹 정보를 불러오는데 실패했습니다.');
    }
  };

  const buildAlbumParams = () => {
    const params = {};
    if (albumsMode === 'latest' && albumsCursor) params.cursor = albumsCursor;
    if (albumsMode === 'date') {
      if (albumsStartDate) params.startDate = albumsStartDate;
      if (albumsEndDate) params.endDate = albumsEndDate;
    }
    return params;
  };

  const fetchCollections = async () => {
    try {
      const res = await getCollections(groupId, { type: collectionType, limit: collectionLimit });
      setCollections(res.data.keywords || []);
    } catch (err) {
      setAlert('컬렉션 목록을 불러오는데 실패했습니다.');
    }
  };

  const fetchCollectionMedia = async (keyword) => {
    try {
      const res = await getCollectionMedia(groupId, keyword.keywordId, { cursor: null });
      setSelectedKeyword(keyword);
      setCollectionMedia(res.data.medias || []);
      setCollectionNextCursor(res.data.nextCursor || null);
    } catch (err) {
      setAlert('컬렉션 미디어를 불러오는데 실패했습니다.');
    }
  };

  const fetchMoreCollectionMedia = async () => {
    if (!selectedKeyword || !collectionNextCursor) return;
    try {
      const res = await getCollectionMedia(groupId, selectedKeyword.keywordId, { cursor: collectionNextCursor });
      setCollectionMedia((prev) => [...prev, ...(res.data.medias || [])]);
      setCollectionNextCursor(res.data.nextCursor || null);
    } catch (err) {
      setAlert('컬렉션 미디어를 불러오는데 실패했습니다.');
    }
  };

  const handleRunTagClustering = async () => {
    setAlert('');
    setIsClustering(true);
    try {
      await runTagClustering();
      setAlert('태그 클러스터링 배치 실행을 요청했습니다.');
    } catch (err) {
      setAlert('태그 클러스터링 배치 요청에 실패했습니다.');
    } finally {
      setIsClustering(false);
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
      setBabyForm({ babyName: '', birthDate: '', gender: 'M' });
      setBabyPhoto(null);
      fetchData();
    } catch (err) {
      setAlert('아기 등록에 실패했습니다.');
    }
  };

  const handleBabyEditSubmit = async (e) => {
    e.preventDefault();
    if (!editingBaby) return;
    const data = new FormData();
    data.append('data', new Blob([JSON.stringify(babyForm)], { type: 'application/json' }));
    if (babyPhoto) data.append('baby_picture', babyPhoto);
    try {
      await updateBaby(groupId, editingBaby.babyId, data);
      setShowBabyEditModal(false);
      setEditingBaby(null);
      setBabyPhoto(null);
      fetchData();
    } catch (err) {
      setAlert('아기 정보 수정에 실패했습니다.');
    }
  };

  const handleMediaSubmit = async (e) => {
    e.preventDefault();
    const data = new FormData();

    const items = mediaFiles.map((file) => ({
      mediaType: 'PHOTO',
      caption: caption,
      takenAt: new Date().toISOString(),
      files: {
        front: { clientFileKey: file.name },
        rear: null,
      },
    }));

    data.append('items', JSON.stringify(items));
    mediaFiles.forEach((file) => {
      data.append('files', file);
    });

    try {
      await uploadMediaBatch(groupId, data);
      setShowMediaModal(false);
      setMediaFiles([]);
      setCaption('');
      fetchData();
    } catch (err) {
      setAlert('미디어 업로드에 실패했습니다.');
    }
  };

  const handleAlbumsFetch = async () => {
    setAlbumsCursor('');
    try {
      const res = await getAlbums(groupId, buildAlbumParams());
      setAlbums(res.data.medias || res.data.items || []);
      setAlbumsNextCursor(res.data.nextCursor || '');
    } catch (err) {
      setAlert('미디어 목록을 불러오는데 실패했습니다.');
    }
  };

  const handleAlbumsNext = async () => {
    if (!albumsNextCursor) return;
    setAlbumsCursor(albumsNextCursor);
    try {
      const res = await getAlbums(groupId, { cursor: albumsNextCursor });
      const nextItems = res.data.medias || res.data.items || [];
      setAlbums((prev) => [...prev, ...nextItems]);
      setAlbumsNextCursor(res.data.nextCursor || '');
    } catch (err) {
      setAlert('미디어 목록을 불러오는데 실패했습니다.');
    }
  };

  const openMediaDetail = async (mediaId) => {
    try {
      const res = await getMediaDetail(groupId, mediaId);
      setMediaDetail(res.data);
      setMediaCaption(res.data.caption || '');
      setShowMediaDetailModal(true);
    } catch (err) {
      setAlert('미디어 상세를 불러오는데 실패했습니다.');
    }
  };

  const handleMediaCaptionUpdate = async () => {
    if (!mediaDetail) return;
    try {
      const res = await updateCaption(groupId, mediaDetail.mediaId, mediaCaption);
      setMediaDetail({ ...mediaDetail, caption: res.data.caption });
      fetchData();
    } catch (err) {
      setAlert('캡션 수정에 실패했습니다.');
    }
  };

  const handleMediaDelete = async () => {
    if (!mediaDetail) return;
    if (!window.confirm('미디어를 삭제하시겠습니까?')) return;
    try {
      await deleteMedia(groupId, mediaDetail.mediaId);
      setShowMediaDetailModal(false);
      setMediaDetail(null);
      fetchData();
    } catch (err) {
      setAlert('미디어 삭제에 실패했습니다.');
    }
  };

  const handleLogout = () => {
    logout();
    navigate('/login');
  };

  const handleBabyPhotosOpen = async (baby) => {
    setEditingBaby(baby);
    try {
      const res = await getBabyPhotos(groupId, baby.babyId, { cursor: null });
      setBabyPhotos(res.data.medias || []);
      setBabyPhotosCursor(res.data.nextCursor || null);
      setShowBabyPhotosModal(true);
    } catch (err) {
      setAlert('아기 사진 목록을 불러오는데 실패했습니다.');
    }
  };

  const handleBabyPhotosMore = async () => {
    if (!editingBaby || !babyPhotosCursor) return;
    try {
      const res = await getBabyPhotos(groupId, editingBaby.babyId, { cursor: babyPhotosCursor });
      setBabyPhotos((prev) => [...prev, ...(res.data.medias || [])]);
      setBabyPhotosCursor(res.data.nextCursor || null);
    } catch (err) {
      setAlert('아기 사진 목록을 불러오는데 실패했습니다.');
    }
  };

  const handleGroupUpdate = async () => {
    setAlert('');
    try {
      await updateGroup(groupId, groupName, groupRelation);
      setShowGroupEditModal(false);
      fetchData();
    } catch (err) {
      setAlert('그룹 정보 수정에 실패했습니다.');
    }
  };

  const handleGroupLeave = async () => {
    if (!window.confirm('그룹을 탈퇴하시겠습니까?')) return;
    try {
      await leaveGroup(groupId);
      navigate('/');
    } catch (err) {
      setAlert('그룹 탈퇴에 실패했습니다.');
    }
  };

  return (
      <Container className="py-4">
        <div className="d-flex justify-content-between align-items-center mb-4">
          <h2 className="mb-0">그룹 관리 {groupInfo?.groupName ? `- ${groupInfo.groupName}` : ''}</h2>
          <div className="d-flex gap-2">
            <Button variant="outline-secondary" onClick={() => navigate('/profile')}>프로필</Button>
            <Button variant="outline-secondary" onClick={() => navigate('/')}>대시보드</Button>
            <Button variant="outline-danger" onClick={handleLogout}>로그아웃</Button>
          </div>
        </div>

        {alert && <Alert variant="danger" onClose={() => setAlert('')} dismissible>{alert}</Alert>}

        <Tab.Container defaultActiveKey="babies">
          <Nav variant="pills" className="mb-4 justify-content-center">
            <Nav.Item><Nav.Link eventKey="babies">아기</Nav.Link></Nav.Item>
            <Nav.Item><Nav.Link eventKey="media">미디어</Nav.Link></Nav.Item>
            <Nav.Item><Nav.Link eventKey="members">멤버</Nav.Link></Nav.Item>
            <Nav.Item><Nav.Link eventKey="collections">컬렉션</Nav.Link></Nav.Item>
            <Nav.Item><Nav.Link eventKey="settings">설정</Nav.Link></Nav.Item>
          </Nav>

          <Tab.Content>
            <Tab.Pane eventKey="babies">
              <div className="d-flex justify-content-end mb-3">
                <Button variant="primary" onClick={() => setShowBabyModal(true)}>아기 등록</Button>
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
                            <Button variant="outline-danger" size="sm" onClick={async () => {
                              if (window.confirm('삭제하시겠습니까?')) {
                                await deleteBaby(groupId, baby.babyId);
                                fetchData();
                              }
                            }}>삭제</Button>
                          </div>
                        </Card.Body>
                      </Card>
                    </Col>
                ))}
              </Row>
            </Tab.Pane>

            <Tab.Pane eventKey="media">
              <Card className="mb-3">
                <Card.Body>
                  <Row className="g-2 align-items-end">
                    <Col md={3}>
                      <Form.Label>보기 방식</Form.Label>
                      <Form.Select value={albumsMode} onChange={(e) => setAlbumsMode(e.target.value)}>
                        <option value="latest">최신순</option>
                        <option value="date">날짜별</option>
                      </Form.Select>
                    </Col>
                    <Col md={3}>
                      <Form.Label>시작일</Form.Label>
                      <Form.Control
                          type="date"
                          value={albumsStartDate}
                          onChange={(e) => setAlbumsStartDate(e.target.value)}
                          disabled={albumsMode !== 'date'}
                      />
                    </Col>
                    <Col md={3}>
                      <Form.Label>종료일</Form.Label>
                      <Form.Control
                          type="date"
                          value={albumsEndDate}
                          onChange={(e) => setAlbumsEndDate(e.target.value)}
                          disabled={albumsMode !== 'date'}
                      />
                    </Col>
                    <Col md={3}>
                      <Button variant="outline-primary" className="w-100" onClick={handleAlbumsFetch}>
                        조회
                      </Button>
                    </Col>
                  </Row>
                  <div className="mt-2">
                    <Button
                      variant="outline-warning"
                      className="w-100"
                      onClick={handleRunTagClustering}
                      disabled={isClustering}
                    >
                      {isClustering ? '실행 중...' : '태그 클러스터링 실행'}
                    </Button>
                  </div>
                </Card.Body>
              </Card>

              <div className="d-flex justify-content-end mb-3">
                <Button variant="success" onClick={() => setShowMediaModal(true)}>미디어 업로드</Button>
              </div>
              <Row>
                {albums.map((media) => (
                    <Col key={media.mediaId} xs={6} md={3} className="mb-3">
                      <Card className="h-100 border-0 shadow-sm overflow-hidden" onClick={() => openMediaDetail(media.mediaId)}>
                        <img
                            src={media.thumbUrl || media.storageUrl}
                            alt="media"
                            style={{ height: '150px', objectFit: 'cover' }}
                        />
                        <Card.Body className="p-2">
                          <small className="text-muted d-block">{new Date(media.takenAt).toLocaleDateString()}</small>
                          <p className="small mb-0 text-truncate">{media.caption || '캡션 없음'}</p>
                          <div className="small text-muted">
                            {media.uploadedBy?.nickname ? `업로더: ${media.uploadedBy.nickname}` : ''}
                          </div>
                          <div className="d-flex gap-1 mt-1">
                            {media.cameraFacing && <Badge bg="secondary">{media.cameraFacing}</Badge>}
                            {media.orientation !== undefined && <Badge bg="light" text="dark">ORI {media.orientation}</Badge>}
                          </div>
                        </Card.Body>
                      </Card>
                    </Col>
                ))}
              </Row>
              {albumsMode === 'latest' && albumsNextCursor && (
                  <div className="text-center">
                    <Button variant="outline-secondary" onClick={handleAlbumsNext}>다음 페이지</Button>
                  </div>
              )}
            </Tab.Pane>

            <Tab.Pane eventKey="members">
              <div className="d-flex justify-content-end mb-3 gap-2">
                <Button variant="info" onClick={() => setShowInviteModal(true)}>초대 코드</Button>
              </div>
              <Card className="shadow-sm border-0">
                <Card.Body>
                  <ul className="list-unstyled mb-0">
                    {members.map((member) => (
                        <li key={member.userId} className="d-flex justify-content-between align-items-center p-3 border-bottom">
                          <div className="d-flex align-items-center">
                            <img src={'https://via.placeholder.com/40'} alt="p" className="rounded-circle me-3" style={{ width: '40px', height: '40px', objectFit: 'cover' }} />
                            <div>
                              <strong>{member.nickname}</strong>
                              <div className="text-muted small">{member.relation}</div>
                            </div>
                          </div>
                          <Badge bg="secondary">{member.role}</Badge>
                        </li>
                    ))}
                  </ul>
                </Card.Body>
              </Card>
            </Tab.Pane>

            <Tab.Pane eventKey="collections">
              <Card className="mb-3">
                <Card.Body>
                  <Row className="g-2 align-items-end">
                    <Col md={4}>
                      <Form.Label>타입</Form.Label>
                      <Form.Select value={collectionType} onChange={(e) => setCollectionType(e.target.value)}>
                        <option value="TAG">TAG</option>
                        <option value="TIME">TIME</option>
                        <option value="PLACE">PLACE</option>
                      </Form.Select>
                    </Col>
                    <Col md={4}>
                      <Form.Label>개수</Form.Label>
                      <Form.Control type="number" value={collectionLimit} onChange={(e) => setCollectionLimit(Number(e.target.value))} />
                    </Col>
                    <Col md={4}>
                      <Button variant="outline-primary" className="w-100" onClick={fetchCollections}>컬렉션 조회</Button>
                    </Col>
                  </Row>
                </Card.Body>
              </Card>

              <Row>
                <Col md={4} className="mb-3">
                  <Card className="h-100">
                    <Card.Body>
                      <Card.Title>키워드 목록</Card.Title>
                      <ul className="list-unstyled mb-0">
                        {collections.map((keyword) => (
                            <li key={keyword.keywordId} className="d-flex justify-content-between align-items-center py-2 border-bottom">
                              <Button variant="link" className="p-0" onClick={() => fetchCollectionMedia(keyword)}>
                                {keyword.keywordValue}
                              </Button>
                              <Badge bg="secondary">{keyword.collectionSize}</Badge>
                            </li>
                        ))}
                      </ul>
                    </Card.Body>
                  </Card>
                </Col>
                <Col md={8} className="mb-3">
                  <Card className="h-100">
                    <Card.Body>
                      <Card.Title>미디어 목록 {selectedKeyword ? `- ${selectedKeyword.keywordValue}` : ''}</Card.Title>
                      <Row>
                        {collectionMedia.map((media) => (
                            <Col key={media.mediaId} xs={6} md={4} className="mb-3">
                              <Card className="h-100 border-0 shadow-sm overflow-hidden" onClick={() => openMediaDetail(media.mediaId)}>
                                <img src={media.thumbUrl || media.storageUrl} alt="media" style={{ height: '120px', objectFit: 'cover' }} />
                                <Card.Body className="p-2">
                                  <small className="text-muted d-block">{new Date(media.takenAt).toLocaleDateString()}</small>
                                  <p className="small mb-0 text-truncate">{media.caption}</p>
                                </Card.Body>
                              </Card>
                            </Col>
                        ))}
                      </Row>
                      {collectionNextCursor && (
                          <div className="text-center">
                            <Button variant="outline-secondary" onClick={fetchMoreCollectionMedia}>더 보기</Button>
                          </div>
                      )}
                    </Card.Body>
                  </Card>
                </Col>
              </Row>
            </Tab.Pane>

            <Tab.Pane eventKey="settings">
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
            </Tab.Pane>
          </Tab.Content>
        </Tab.Container>

        <Modal show={showBabyModal} onHide={() => setShowBabyModal(false)}>
          <Modal.Header closeButton><Modal.Title>아기 등록</Modal.Title></Modal.Header>
          <Modal.Body>
            <Form onSubmit={handleBabySubmit}>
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
              <Button variant="primary" type="submit" className="w-100">등록하기</Button>
            </Form>
          </Modal.Body>
        </Modal>

        <Modal show={showBabyEditModal} onHide={() => setShowBabyEditModal(false)}>
          <Modal.Header closeButton><Modal.Title>아기 정보 수정</Modal.Title></Modal.Header>
          <Modal.Body>
            <Form onSubmit={handleBabyEditSubmit}>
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
              <Button variant="primary" type="submit" className="w-100">수정하기</Button>
            </Form>
          </Modal.Body>
        </Modal>

        <Modal show={showBabyPhotosModal} onHide={() => setShowBabyPhotosModal(false)} size="lg">
          <Modal.Header closeButton><Modal.Title>아기 사진 목록</Modal.Title></Modal.Header>
          <Modal.Body>
            <Row>
              {babyPhotos.map((media) => (
                  <Col key={media.mediaId} xs={6} md={4} className="mb-3">
                    <Card className="h-100 border-0 shadow-sm overflow-hidden" onClick={() => openMediaDetail(media.mediaId)}>
                      <img src={media.thumbUrl || media.storageUrl} alt="media" style={{ height: '120px', objectFit: 'cover' }} />
                      <Card.Body className="p-2">
                        <small className="text-muted d-block">{new Date(media.takenAt).toLocaleDateString()}</small>
                        <p className="small mb-0 text-truncate">{media.caption}</p>
                      </Card.Body>
                    </Card>
                  </Col>
              ))}
            </Row>
            {babyPhotosCursor && (
                <div className="text-center">
                  <Button variant="outline-secondary" onClick={handleBabyPhotosMore}>더 보기</Button>
                </div>
            )}
          </Modal.Body>
        </Modal>

        <Modal show={showMediaModal} onHide={() => setShowMediaModal(false)}>
          <Modal.Header closeButton><Modal.Title>미디어 업로드</Modal.Title></Modal.Header>
          <Modal.Body>
            <Form onSubmit={handleMediaSubmit}>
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

        <Modal show={showMediaDetailModal} onHide={() => setShowMediaDetailModal(false)}>
          <Modal.Header closeButton><Modal.Title>미디어 상세</Modal.Title></Modal.Header>
          <Modal.Body>
            {mediaDetail && (
                <>
                  <img src={mediaDetail.storageUrl} alt="media" className="img-fluid mb-3" />
                  <div className="mb-2 text-muted">업로더: {mediaDetail.uploadedBy?.nickname || '-'}</div>
                  <div className="mb-2 text-muted">
                    촬영: {mediaDetail.takenAt ? new Date(mediaDetail.takenAt).toLocaleString() : '-'}
                  </div>
                  <div className="mb-2 text-muted">
                    {mediaDetail.cameraFacing ? `카메라: ${mediaDetail.cameraFacing}` : ''}
                    {mediaDetail.orientation !== undefined ? ` / ORI ${mediaDetail.orientation}` : ''}
                  </div>
                  <Form.Group className="mb-3">
                    <Form.Label>캡션</Form.Label>
                    <Form.Control as="textarea" rows={2} value={mediaCaption} onChange={(e) => setMediaCaption(e.target.value)} />
                  </Form.Group>
                  <div className="d-flex justify-content-between">
                    <Button variant="outline-primary" onClick={handleMediaCaptionUpdate}>캡션 저장</Button>
                    <Button variant="outline-danger" onClick={handleMediaDelete}>삭제</Button>
                  </div>
                </>
            )}
          </Modal.Body>
        </Modal>

        <Modal show={showInviteModal} onHide={() => setShowInviteModal(false)}>
          <Modal.Header closeButton><Modal.Title>그룹 초대 코드</Modal.Title></Modal.Header>
          <Modal.Body>
            {inviteCodes && (
                <>
                  <div className="mb-3 p-3 bg-light rounded">
                    <label className="text-muted small d-block">멤버 초대 코드</label>
                    <div className="d-flex justify-content-between align-items-center">
                      <code className="h5 mb-0 text-primary">{inviteCodes.inviteCodeMember}</code>
                      <Button size="sm" variant="outline-primary" onClick={() => navigator.clipboard.writeText(inviteCodes.inviteCodeMember)}>복사</Button>
                    </div>
                  </div>
                  <div className="p-3 bg-light rounded">
                    <label className="text-muted small d-block">뷰어 초대 코드</label>
                    <div className="d-flex justify-content-between align-items-center">
                      <code className="h5 mb-0 text-secondary">{inviteCodes.inviteCodeViewer}</code>
                      <Button size="sm" variant="outline-secondary" onClick={() => navigator.clipboard.writeText(inviteCodes.inviteCodeViewer)}>복사</Button>
                    </div>
                  </div>
                  <div className="mt-3">
                    <Button variant="outline-warning" onClick={async () => {
                      const res = await refreshInviteCodes(groupId);
                      setInviteCodes(res.data);
                    }}>초대 코드 갱신</Button>
                  </div>
                </>
            )}
          </Modal.Body>
        </Modal>

        <Modal show={showGroupEditModal} onHide={() => setShowGroupEditModal(false)}>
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
            <Button variant="secondary" onClick={() => setShowGroupEditModal(false)}>취소</Button>
            <Button variant="primary" onClick={handleGroupUpdate}>저장</Button>
          </Modal.Footer>
        </Modal>
      </Container>
  );
};

export default GroupDetail;
