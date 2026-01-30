import React from 'react';
import { Modal, Button } from 'react-bootstrap';
import { refreshInviteCodes } from '../../api/group';

const InviteCodeModal = ({ show, handleClose, inviteCodes, groupId, setInviteCodes }) => {
  const handleRefresh = async () => {
    const res = await refreshInviteCodes(groupId);
    setInviteCodes(res.data);
  };

  return (
    <Modal show={show} onHide={handleClose}>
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
              <Button variant="outline-warning" onClick={handleRefresh}>초대 코드 갱신</Button>
            </div>
          </>
        )}
      </Modal.Body>
    </Modal>
  );
};

export default InviteCodeModal;