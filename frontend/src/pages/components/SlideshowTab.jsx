import React, { useState, useEffect } from 'react';
import { Row, Col, Card, Button, Form, ListGroup, Spinner, Alert } from 'react-bootstrap';
import { createSlideshow, listSlideshows, getSlideshow } from '../../api/slideshow';
import { getCollections } from '../../api/collections';

const SlideshowTab = ({ groupId }) => {
  const [slideshows, setSlideshows] = useState([]);
  const [selectedSlideshow, setSelectedSlideshow] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  const [collections, setCollections] = useState([]);
  const [createForm, setCreateForm] = useState({
    projectType: 'PERIOD',
    startDate: '',
    endDate: '',
    keywordId: ''
  });

  useEffect(() => {
    fetchSlideshows();
    fetchKeywords();
  }, [groupId]);

  const fetchSlideshows = async () => {
    setLoading(true);
    try {
      const res = await listSlideshows(groupId);
      setSlideshows(res.data || []);
    } catch (err) {
      setError('슬라이드쇼 목록을 불러오는데 실패했습니다.');
    } finally {
      setLoading(false);
    }
  };

  const fetchKeywords = async () => {
    try {
      const res = await getCollections(groupId, { type: 'TAG', limit: 100 });
      setCollections(res.data.keywords || []);
    } catch (err) {
      console.error('Failed to fetch keywords:', err);
    }
  };

  const handleSelectSlideshow = async (slideshowId) => {
    setLoading(true);
    try {
      const res = await getSlideshow(groupId, slideshowId);
      setSelectedSlideshow(res.data);
    } catch (err) {
      setError('슬라이드쇼를 불러오는데 실패했습니다.');
    } finally {
      setLoading(false);
    }
  };

  const handleCreateSlideshow = async (e) => {
    e.preventDefault();
    setLoading(true);
    setError('');
    try {
      const requestData = { ...createForm };
      if (requestData.projectType !== 'KEYWORD') {
        delete requestData.keywordId;
      }
      await createSlideshow(groupId, requestData);
      setCreateForm({ projectType: 'PERIOD', startDate: '', endDate: '', keywordId: '' });
      fetchSlideshows(); // Refresh the list
    } catch (err) {
      setError('슬라이드쇼 생성에 실패했습니다.');
    } finally {
      setLoading(false);
    }
  };

  const handleFormChange = (e) => {
    const { name, value } = e.target;
    setCreateForm(prev => ({ ...prev, [name]: value }));
  };

  return (
    <div>
      {error && <Alert variant="danger" onClose={() => setError('')} dismissible>{error}</Alert>}
      <Row>
        <Col md={4}>
          <Card className="mb-3">
            <Card.Body>
              <Card.Title>새 슬라이드쇼 만들기</Card.Title>
              <Form onSubmit={handleCreateSlideshow}>
                <Form.Group className="mb-3">
                  <Form.Label>프로젝트 타입</Form.Label>
                  <Form.Select name="projectType" value={createForm.projectType} onChange={handleFormChange}>
                    <option value="PERIOD">시간</option>
                    <option value="KEYWORD">키워드</option>
                  </Form.Select>
                </Form.Group>
                {createForm.projectType === 'PERIOD' && (
                  <>
                    <Form.Group className="mb-3">
                      <Form.Label>시작일</Form.Label>
                      <Form.Control type="date" name="startDate" value={createForm.startDate} onChange={handleFormChange} required />
                    </Form.Group>
                    <Form.Group className="mb-3">
                      <Form.Label>종료일</Form.Label>
                      <Form.Control type="date" name="endDate" value={createForm.endDate} onChange={handleFormChange} required />
                    </Form.Group>
                  </>
                )}
                {createForm.projectType === 'KEYWORD' && (
                  <Form.Group className="mb-3">
                    <Form.Label>키워드</Form.Label>
                    <Form.Select name="keywordId" value={createForm.keywordId} onChange={handleFormChange} required>
                      <option value="">키워드를 선택하세요</option>
                      {collections.map(k => (
                        <option key={k.keywordId} value={k.keywordId}>{k.keywordValue}</option>
                      ))}
                    </Form.Select>
                  </Form.Group>
                )}
                <Button type="submit" variant="primary" className="w-100" disabled={loading}>
                  {loading ? <Spinner as="span" animation="border" size="sm" /> : '생성 요청'}
                </Button>
              </Form>
            </Card.Body>
          </Card>

          <Card>
            <Card.Header>슬라이드쇼 목록</Card.Header>
            <ListGroup variant="flush">
              {slideshows.map(s => (
                <ListGroup.Item key={s.slideshowId} action onClick={() => handleSelectSlideshow(s.slideshowId)}>
                  <div className="d-flex justify-content-between align-items-center">
                    <span>{s.slideshowId.substring(0, 8)}</span>
                    <img src={s.resultThumbUrl || 'https://via.placeholder.com/60x40'} alt="thumbnail" style={{ width: '60px', height: '40px', objectFit: 'cover' }} />
                  </div>
                </ListGroup.Item>
              ))}
            </ListGroup>
          </Card>
        </Col>
        <Col md={8}>
          <Card>
            <Card.Body className="text-center">
              {loading && <Spinner animation="border" />}
              {!loading && selectedSlideshow && selectedSlideshow.resultUrl ? (
                <video src={selectedSlideshow.resultUrl} controls autoPlay className="w-100" style={{ maxHeight: '600px' }}>
                  Your browser does not support the video tag.
                </video>
              ) : (
                <div className="text-center p-5 bg-light">
                  <p className="text-muted">슬라이드쇼를 선택하여 비디오를 재생하세요.</p>
                </div>
              )}
              {!loading && selectedSlideshow && !selectedSlideshow.resultUrl && (
                <div className="text-center p-5 bg-light">
                  <p className="text-muted">슬라이드쇼가 생성 중입니다. 잠시 후 다시 시도해주세요.</p>
                  <Spinner animation="border" variant="primary" />
                </div>
              )}
            </Card.Body>
          </Card>
        </Col>
      </Row>
    </div>
  );
};

export default SlideshowTab;
