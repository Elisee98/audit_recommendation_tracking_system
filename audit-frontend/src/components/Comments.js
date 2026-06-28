import React, { useState, useEffect } from 'react';
import { commentService } from '../services/api';
import './Comments.css';

const Comments = ({ recommendationId }) => {
  const [comments, setComments] = useState([]);
  const [newComment, setNewComment] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    loadComments();
  }, [recommendationId]);

  const loadComments = async () => {
    try {
      const commentsData = await commentService.getComments(recommendationId);
      setComments(commentsData);
    } catch (err) {
      console.error('Failed to load comments:', err);
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!newComment.trim()) {
      return;
    }

    setLoading(true);
    setError('');

    try {
      await commentService.addComment(recommendationId, newComment);
      setNewComment('');
      loadComments();
    } catch (err) {
      setError(err.message || 'Failed to add comment');
    } finally {
      setLoading(false);
    }
  };

  const handleDelete = async (commentId) => {
    if (!window.confirm('Are you sure you want to delete this comment?')) {
      return;
    }

    try {
      await commentService.deleteComment(commentId);
      loadComments();
    } catch (err) {
      setError(err.message || 'Failed to delete comment');
    }
  };

  const getUserEmail = () => localStorage.getItem('userEmail');

  const formatDate = (dateString) => {
    const date = new Date(dateString);
    return date.toLocaleString();
  };

  return (
    <div className="comments-container">
      <h3>Comments & Discussion</h3>

      {error && <div className="alert alert-error">{error}</div>}

      <form onSubmit={handleSubmit} className="comment-form">
        <textarea
          value={newComment}
          onChange={(e) => setNewComment(e.target.value)}
          placeholder="Add a comment... Describe what has been done to implement the recommendation or comment on the purpose of documents being submitted."
          rows={4}
          disabled={loading}
          className="comment-input"
        />
        <button type="submit" className="btn-primary" disabled={loading || !newComment.trim()}>
          {loading ? 'Posting...' : 'Add Comment'}
        </button>
      </form>

      <div className="comments-list">
        {comments.length === 0 ? (
          <p className="no-comments">No comments yet. Be the first to comment!</p>
        ) : (
          comments.map((comment) => (
            <div key={comment.id} className="comment-item">
              <div className="comment-header">
                <div className="comment-author">
                  <strong>{comment.commenterName || comment.commentedBy}</strong>
                  {comment.commenterRole && (
                    <span className="comment-role"> ({comment.commenterRole})</span>
                  )}
                </div>
                <div className="comment-date">{formatDate(comment.createdAt)}</div>
              </div>
              <div className="comment-text">{comment.commentText}</div>
              {comment.commentedBy === getUserEmail() && (
                <button
                  onClick={() => handleDelete(comment.id)}
                  className="btn-delete-comment"
                >
                  Delete
                </button>
              )}
            </div>
          ))
        )}
      </div>
    </div>
  );
};

export default Comments;

