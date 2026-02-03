import React from 'react';
import { Row, Col, Card, Button, Form, Badge } from 'react-bootstrap';

const MediaTab = ({
  albums,
  albumsMode,
  setAlbumsMode,
  albumsStartDate,
  setAlbumsStartDate,
  albumsEndDate,
  setAlbumsEndDate,
  handleAlbumsFetch,
  isClustering,
  handleRunTagClustering,
  setShowMediaModal,
  openMediaDetail,
  albumsNextCursor,
  handleAlbumsNext,
  isOwner,
  isRegenerating,
  handleRegenerateThumbnails,
}) => {
  return (
    <>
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
          <div className="mt-2 d-flex gap-2">
            <Button
              variant="outline-warning"
              className="w-100"
              onClick={handleRunTagClustering}
              disabled={isClustering}
            >
              {isClustering ? '실행 중...' : '태그 클러스터링 실행'}
            </Button>
            {isOwner && (
              <Button
                variant="outline-danger"
                className="w-100"
                onClick={handleRegenerateThumbnails}
                disabled={isRegenerating}
              >
                {isRegenerating ? '실행 중...' : '썸네일 재생성'}
              </Button>
            )}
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
              <div style={{ display: 'flex', height: '150px' }}>
                <img
                  src={media.thumbUrl || media.storageUrl}
                  alt="media"
                  style={{ flex: 1, width: '50%', objectFit: 'cover', overflow: 'hidden' }}
                />
                {media.frontThumbUrl && (
                  <img
                    src={media.frontThumbUrl}
                    alt="media front"
                    style={{ flex: 1, width: '50%', objectFit: 'cover', overflow: 'hidden' }}
                  />
                )}
              </div>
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
    </>
  );
};

export default MediaTab;