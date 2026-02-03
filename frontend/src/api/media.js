import api from './axios';

export const uploadMediaBatch = (groupId, formData, idempotencyKey) => {
  const headers = { 'Content-Type': 'multipart/form-data' };
  if (idempotencyKey) {
    headers['Idempotency-Key'] = idempotencyKey;
  }
  return api.post(`/groups/${groupId}/media/batch`, formData, { headers });
};

export const getAlbums = (groupId, params) => api.get(`/groups/${groupId}/albums`, { params });

export const getMediaDetail = (groupId, mediaId) => api.get(`/groups/${groupId}/media/${mediaId}`);

export const updateCaption = (groupId, mediaId, caption) => api.put(`/groups/${groupId}/media/${mediaId}/caption`, { caption });

export const deleteMedia = (groupId, mediaId) => api.delete(`/groups/${groupId}/media/${mediaId}`);

export const regenerateThumbnails = (groupId) => api.post(`/groups/${groupId}/media/regenerate-thumbnails`);
