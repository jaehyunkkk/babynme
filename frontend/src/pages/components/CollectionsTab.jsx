import React from 'react';
import { Row, Col, Card, Button, Form, Badge } from 'react-bootstrap';

const CollectionsTab = ({
  collectionType,
  setCollectionType,
  collectionLimit,
  setCollectionLimit,
  fetchCollections,
  collections,
  fetchCollectionMedia,
  selectedKeyword,
  collectionMedia,
  openMediaDetail,
  collectionNextCursor,
  fetchMoreCollectionMedia
}) => {
  return (
    <>
      <Card className="mb-3">
        <Card.Body>
          <Row className="g-2 align-items-end">
            <Col md={4}>
              <Form.Label>타입</Form.Label>
              <Form.Select value={collectionType} onChange={(e) => setCollectionType(e.target.value)}>
                <option value="TAG">TAG</option>
                <option value="PERIOD">PERIOD</option>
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
                    <div>
                      <Button variant="link" className="p-0 me-2" onClick={() => fetchCollectionMedia(keyword)}>
                        {keyword.keywordValue}
                      </Button>
                      {keyword.categoryValue && <Badge bg="info">{keyword.categoryValue}</Badge>}
                    </div>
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
    </>
  );
};

export default CollectionsTab;