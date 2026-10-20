class EventQueue {
  constructor({ maxSize = 5000 } = {}) {
    this.maxSize = maxSize;
    this.items = [];
    this.dropped = 0;
    this.accepted = 0;
    this.flushed = 0;
    this.flushFailed = 0;
  }

  enqueue(event, { countAccepted = true } = {}) {
    if (this.items.length >= this.maxSize) {
      this.items.shift();
      this.dropped += 1;
    }
    this.items.push(event);
    if (countAccepted) {
      this.accepted += 1;
    }
  }

  drain(limit) {
    return this.items.splice(0, limit);
  }

  size() {
    return this.items.length;
  }

  droppedCount() {
    return this.dropped;
  }

  acceptedCount() {
    return this.accepted;
  }

  flushedCount() {
    return this.flushed;
  }

  flushFailedCount() {
    return this.flushFailed;
  }

  markFlushed(count) {
    this.flushed += count;
  }

  markFlushFailed(count) {
    this.flushFailed += count;
  }
}

module.exports = EventQueue;
