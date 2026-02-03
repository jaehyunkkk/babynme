import React from 'react';
import { Card, Button, Badge } from 'react-bootstrap';

const MembersTab = ({ members, setShowInviteModal, isOwner }) => {
  return (
    <>
      <div className="d-flex justify-content-end mb-3 gap-2">
        {isOwner && <Button variant="info" onClick={() => setShowInviteModal(true)}>초대 코드</Button>}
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
    </>
  );
};

export default MembersTab;