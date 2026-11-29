'use strict'

const { Router } = require('express')
const boards = require('4chan-boards')
const { bannerMsgs, invalidMsg } = require('../util/messages')

const router = Router()
const defaultLocals = {
  style: '/style.css',
  messages: [...bannerMsgs]
}
const blueLocals = {
  style: '/style-blue.css',
  messages: [...bannerMsgs]
}

router.get('/', (req, res) => {
  res.render('index', defaultLocals)
})

router.get('/:board/thread/:threadNo', (req, res) => {
  const { board } = req.params
  let locals

  switch (boards.getType(board)) {
    case boards.NSFW:
      locals = defaultLocals
      break
    case boards.ADMIN:
    case boards.SFW:
      locals = blueLocals
      break
    default:
      locals = Object.assign({}, defaultLocals, {
        messages: [invalidMsg, ...bannerMsgs]
      })
      break
  }

  res.render('index', locals)
})

module.exports = router
