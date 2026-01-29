import api from './axios';

export const getCollections = (groupId, params) => api.get(`/groups/${groupId}/collections`, { params });
export const getCollectionMedia = (groupId, keywordId, params) =>
  api.get(`/groups/${groupId}/collections/${keywordId}`, { params });
