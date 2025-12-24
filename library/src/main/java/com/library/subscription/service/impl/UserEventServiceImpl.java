package com.library.subscription.service.impl;

import com.library.subscription.entity.UserEvent;
import com.library.subscription.mapper.UserEventMapper;
import com.library.subscription.service.UserEventService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class UserEventServiceImpl implements UserEventService {

    @Autowired
    private UserEventMapper userEventMapper;

    @Override
    public void saveEvent(UserEvent event) {
        // Use MyBatis-Plus base mapper to insert
        userEventMapper.insert(event);
    }
}
