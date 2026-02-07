import React, { useEffect, useState } from 'react';
import { Container, Button, Nav, Tab, Alert } from 'react-bootstrap';
import { useParams, useNavigate } from 'react-router-dom';
import { useAuth } from '../context/AuthContext';
import { getBabies, createBaby, updateBaby, getBabyPhotos } from '../api/baby';
import { getAlbums, uploadMediaBatch, getMediaDetail, updateCaption, updateTakenAt, updateMediaFiles, updateUploader, deleteMedia } from '../api/media';
import { getInviteCodes, getGroupMembers, updateGroup, leaveGroup, getMyGroup } from '../api/group';
import { getCollections, getCollectionMedia } from '../api/collections';
import { runTagClustering } from '../api/batch';
import { regenerateThumbnails } from '../api/media';

import BabyTab from './components/BabyTab';
import MediaTab from './components/MediaTab';
import MembersTab from './components/MembersTab';
import CollectionsTab from './components/CollectionsTab';
import SettingsTab from './components/SettingsTab';
import BabyModal from './components/BabyModal';
import BabyPhotosModal from './components/BabyPhotosModal';
import MediaUploadModal from './components/MediaUploadModal';
import MediaDetailModal from './components/MediaDetailModal';
import InviteCodeModal from './components/InviteCodeModal';
import GroupEditModal from './components/GroupEditModal';
import SlideshowTab from './components/SlideshowTab';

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
  const [isRegenerating, setIsRegenerating] = useState(false);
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

  const [frontFile, setFrontFile] = useState(null);
  const [rearFile, setRearFile] = useState(null);
  const [caption, setCaption] = useState('');
  const [takenAt, setTakenAt] = useState(new Date());
  const [mediaDetail, setMediaDetail] = useState(null);
  const [mediaCaption, setMediaCaption] = useState('');
  const [mediaTakenAt, setMediaTakenAt] = useState(new Date());
  const [mediaFrontFile, setMediaFrontFile] = useState(null);
  const [mediaRearFile, setMediaRearFile] = useState(null);
  const [mediaUploaderId, setMediaUploaderId] = useState('');

  const [groupName, setGroupName] = useState('');
  const [groupRelation, setGroupRelation] = useState('MOTHER');
  const [isOwner, setIsOwner] = useState(false);

  const fetchData = async () => {
    try {
      // 1. Fetch group info first to get the user's role
      const groupRes = await getMyGroup();
      let owner = false;
      if (groupRes.data && groupRes.data.groupId === groupId) {
        setGroupInfo(groupRes.data);
        setGroupName(groupRes.data.groupName || '');
        setGroupRelation(groupRes.data.relation || 'MOTHER');
        if (groupRes.data.role === 'OWNER') {
          owner = true;
          setIsOwner(true);
        }
      }

      // 2. Fetch other data
      const promises = [
        getBabies(groupId),
        getAlbums(groupId, buildAlbumParams()),
        getGroupMembers(groupId),
      ];

      if (owner) {
        promises.push(getInviteCodes(groupId));
      }

      const [babiesRes, albumsRes, membersRes, inviteRes] = await Promise.all(promises);

      setBabies(babiesRes.data.babies || []);
      setAlbums(albumsRes.data.medias || albumsRes.data.items || []);
      setAlbumsNextCursor(albumsRes.data.nextCursor || '');
      setMembers(membersRes.data.groupMembers || []);

      if (owner && inviteRes) {
        setInviteCodes(inviteRes.data);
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
      await runTagClustering(groupId);
      setAlert('태그 클러스터링 배치 실행을 요청했습니다.');
    } catch (err) {
      setAlert('태그 클러스터링 배치 요청에 실패했습니다.');
    } finally {
      setIsClustering(false);
    }
  };

  const handleRegenerateThumbnails = async () => {
    setAlert('');
    setIsRegenerating(true);
    try {
      await regenerateThumbnails(groupId);
      setAlert('썸네일 재생성 요청을 보냈습니다. 잠시 후 새로고침하여 확인해주세요.');
    } catch (err) {
      setAlert('썸네일 재생성 요청에 실패했습니다.');
    } finally {
      setIsRegenerating(false);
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
    if (!frontFile && !rearFile) {
      setAlert('전면 또는 후면 사진 중 하나 이상을 선택해야 합니다.');
      return;
    }

    const data = new FormData();
    const clientMediaKey = `media-${Date.now()}`;
    const items = [{
      clientMediaKey: clientMediaKey,
      mediaType: 'PHOTO',
      caption: caption,
      takenAt: takenAt.toISOString(),
      files: {
        front: frontFile ? { clientFileKey: frontFile.name } : null,
        rear: rearFile ? { clientFileKey: rearFile.name } : null,
      },
    }];

    data.append('items', JSON.stringify(items));
    if (frontFile) {
      data.append('files', frontFile);
    }
    if (rearFile) {
      data.append('files', rearFile);
    }

    try {
      await uploadMediaBatch(groupId, data);
      setShowMediaModal(false);
      setFrontFile(null);
      setRearFile(null);
      setCaption('');
      setTakenAt(new Date());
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
      setMediaTakenAt(res.data.takenAt ? new Date(res.data.takenAt) : new Date());
      setMediaFrontFile(null);
      setMediaRearFile(null);
      setMediaUploaderId(res.data.uploadedBy?.userId || '');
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

  const handleMediaTakenAtUpdate = async () => {
    if (!mediaDetail || !mediaTakenAt) return;
    try {
      await updateTakenAt(groupId, mediaDetail.mediaId, mediaTakenAt.toISOString());
      setMediaDetail({ ...mediaDetail, takenAt: mediaTakenAt.toISOString() });
      fetchData();
    } catch (err) {
      setAlert('??짜 ?섏젙???ㅽ뙣?덉뒿?덈떎.');
    }
  };

  const handleMediaFilesUpdate = async () => {
    if (!mediaDetail) return;
    if (!mediaFrontFile && !mediaRearFile) {
      setAlert('전면 또는 후면 사진 중 하나 이상을 선택해야 합니다.');
      return;
    }
    try {
      await updateMediaFiles(groupId, mediaDetail.mediaId, mediaFrontFile, mediaRearFile);
      const res = await getMediaDetail(groupId, mediaDetail.mediaId);
      setMediaDetail(res.data);
      setMediaFrontFile(null);
      setMediaRearFile(null);
      setMediaUploaderId(res.data.uploadedBy?.userId || '');
      fetchData();
    } catch (err) {
      setAlert('사진 변경에 실패했습니다.');
    }
  };

  const handleMediaUploaderUpdate = async () => {
    if (!mediaDetail || !mediaUploaderId) return;
    try {
      await updateUploader(groupId, mediaDetail.mediaId, mediaUploaderId);
      const res = await getMediaDetail(groupId, mediaDetail.mediaId);
      setMediaDetail(res.data);
      setMediaUploaderId(res.data.uploadedBy?.userId || '');
      fetchData();
    } catch (err) {
      setAlert('업로더 변경에 실패했습니다.');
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
          <Nav.Item><Nav.Link eventKey="slideshow">슬라이드쇼</Nav.Link></Nav.Item>
          <Nav.Item><Nav.Link eventKey="settings">설정</Nav.Link></Nav.Item>
        </Nav>

        <Tab.Content>
          <Tab.Pane eventKey="babies">
            <BabyTab
              babies={babies}
              groupId={groupId}
              fetchData={fetchData}
              showBabyModal={() => setShowBabyModal(true)}
              setEditingBaby={setEditingBaby}
              setBabyForm={setBabyForm}
              setShowBabyEditModal={setShowBabyEditModal}
              handleBabyPhotosOpen={handleBabyPhotosOpen}
            />
          </Tab.Pane>
          <Tab.Pane eventKey="media">
            <MediaTab
              albums={albums}
              albumsMode={albumsMode}
              setAlbumsMode={setAlbumsMode}
              albumsStartDate={albumsStartDate}
              setAlbumsStartDate={setAlbumsStartDate}
              albumsEndDate={albumsEndDate}
              setAlbumsEndDate={setAlbumsEndDate}
              handleAlbumsFetch={handleAlbumsFetch}
              isClustering={isClustering}
              handleRunTagClustering={handleRunTagClustering}
              setShowMediaModal={() => setShowMediaModal(true)}
              openMediaDetail={openMediaDetail}
              albumsNextCursor={albumsNextCursor}
              handleAlbumsNext={handleAlbumsNext}
              isOwner={isOwner}
              isRegenerating={isRegenerating}
              handleRegenerateThumbnails={handleRegenerateThumbnails}
            />
          </Tab.Pane>
          <Tab.Pane eventKey="members">
            <MembersTab members={members} setShowInviteModal={() => setShowInviteModal(true)} isOwner={isOwner} />
          </Tab.Pane>
          <Tab.Pane eventKey="collections">
            <CollectionsTab
              collectionType={collectionType}
              setCollectionType={setCollectionType}
              collectionLimit={collectionLimit}
              setCollectionLimit={setCollectionLimit}
              fetchCollections={fetchCollections}
              collections={collections}
              fetchCollectionMedia={fetchCollectionMedia}
              selectedKeyword={selectedKeyword}
              collectionMedia={collectionMedia}
              openMediaDetail={openMediaDetail}
              collectionNextCursor={collectionNextCursor}
              fetchMoreCollectionMedia={fetchMoreCollectionMedia}
            />
          </Tab.Pane>
          <Tab.Pane eventKey="slideshow">
            <SlideshowTab
              groupId={groupId}
            />
          </Tab.Pane>
          <Tab.Pane eventKey="settings">
            <SettingsTab
              setShowGroupEditModal={() => setShowGroupEditModal(true)}
              handleGroupLeave={handleGroupLeave}
            />
          </Tab.Pane>
        </Tab.Content>
      </Tab.Container>

      <BabyModal
        show={showBabyModal}
        handleClose={() => setShowBabyModal(false)}
        handleSubmit={handleBabySubmit}
        babyForm={babyForm}
        setBabyForm={setBabyForm}
        setBabyPhoto={setBabyPhoto}
        isEditMode={false}
      />

      <BabyModal
        show={showBabyEditModal}
        handleClose={() => setShowBabyEditModal(false)}
        handleSubmit={handleBabyEditSubmit}
        babyForm={babyForm}
        setBabyForm={setBabyForm}
        setBabyPhoto={setBabyPhoto}
        isEditMode={true}
      />

      <BabyPhotosModal
        show={showBabyPhotosModal}
        handleClose={() => setShowBabyPhotosModal(false)}
        babyPhotos={babyPhotos}
        openMediaDetail={openMediaDetail}
        babyPhotosCursor={babyPhotosCursor}
        handleBabyPhotosMore={handleBabyPhotosMore}
      />

      <MediaUploadModal
        show={showMediaModal}
        handleClose={() => setShowMediaModal(false)}
        handleSubmit={handleMediaSubmit}
        frontFile={frontFile}
        setFrontFile={setFrontFile}
        rearFile={rearFile}
        setRearFile={setRearFile}
        caption={caption}
        setCaption={setCaption}
        takenAt={takenAt}
        setTakenAt={setTakenAt}
      />

      <MediaDetailModal
        show={showMediaDetailModal}
        handleClose={() => setShowMediaDetailModal(false)}
        mediaDetail={mediaDetail}
        mediaCaption={mediaCaption}
        setMediaCaption={setMediaCaption}
        mediaTakenAt={mediaTakenAt}
        setMediaTakenAt={setMediaTakenAt}
        mediaFrontFile={mediaFrontFile}
        setMediaFrontFile={setMediaFrontFile}
        mediaRearFile={mediaRearFile}
        setMediaRearFile={setMediaRearFile}
        members={members}
        mediaUploaderId={mediaUploaderId}
        setMediaUploaderId={setMediaUploaderId}
        handleMediaCaptionUpdate={handleMediaCaptionUpdate}
        handleMediaTakenAtUpdate={handleMediaTakenAtUpdate}
        handleMediaFilesUpdate={handleMediaFilesUpdate}
        handleMediaUploaderUpdate={handleMediaUploaderUpdate}
        handleMediaDelete={handleMediaDelete}
      />

      <InviteCodeModal
        show={showInviteModal}
        handleClose={() => setShowInviteModal(false)}
        inviteCodes={inviteCodes}
        groupId={groupId}
        setInviteCodes={setInviteCodes}
      />

      <GroupEditModal
        show={showGroupEditModal}
        handleClose={() => setShowGroupEditModal(false)}
        groupName={groupName}
        setGroupName={setGroupName}
        groupRelation={groupRelation}
        setGroupRelation={setGroupRelation}
        handleGroupUpdate={handleGroupUpdate}
      />
    </Container>
  );
};

export default GroupDetail;
