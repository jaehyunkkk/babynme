import api from './axios';

export const getBabies = (groupId) => api.get(`/groups/${groupId}/babies`);

export const createBaby = (groupId, formData) => api.post(`/groups/${groupId}/babies`, formData, {
  headers: { 'Content-Type': 'multipart/form-data' }
});

export const updateBaby = (groupId, babyId, formData) => api.put(`/groups/${groupId}/babies/${babyId}`, formData, {
  headers: { 'Content-Type': 'multipart/form-data' }
});

export const deleteBaby = (groupId, babyId) => api.delete(`/groups/${groupId}/babies/${babyId}`);

export const getBabyPhotos = (groupId, babyId, params) => api.get(`/groups/${groupId}/babies/${babyId}/photos`, { params });
