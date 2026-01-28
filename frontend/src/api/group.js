import api from './axios';

export const createGroup = (groupName, relation) => api.post('/groups', { groupName, relation });
export const updateGroup = (groupId, groupName, relation) => api.put(`/groups/${groupId}`, { groupName, relation });
export const getMyGroup = () => api.get('/groups/me');
export const getGroupMembers = (groupId) => api.get(`/groups/${groupId}/members`);
export const getInviteCodes = (groupId) => api.get(`/groups/${groupId}/invites`);
export const refreshInviteCodes = (groupId) => api.post(`/groups/${groupId}/invites/refresh`);
export const joinByInviteCode = (inviteCode, relation) => api.post(`/groups/invite/${inviteCode}`, { relation });
export const getGroupInfoByInvite = (inviteCode) => api.get(`/groups/invite/${inviteCode}`);
export const leaveGroup = (groupId) => api.post(`/groups/${groupId}/leave`);
