/*
 * Licensed to the Apache Software Foundation (ASF) under one or more
 * contributor license agreements.  See the NOTICE file distributed with
 * this work for additional information regarding copyright ownership.
 * The ASF licenses this file to You under the Apache License, Version 2.0
 * (the "License"); you may not use this file except in compliance with
 * the License.  You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.nageoffer.shortlink.project.common.enums;

import com.nageoffer.shortlink.project.common.convention.exception.ClientException;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.Date;
import java.util.Objects;

/**
 * 有效期类型
 * 公众号：马丁玩编程，回复：加群，添加马哥微信（备注：link）获取项目资料
 */
@RequiredArgsConstructor
public enum VailDateTypeEnum {

    /**
     * 永久有效期
     */
    PERMANENT(0),

    /**
     * 自定义有效期
     */
    CUSTOM(1);

    @Getter
    private final int type;

    /** 永久短链清除残留日期，自定义短链必须在未来失效。 */
    public static Date normalize(Integer type, Date validDate) {
        if (Objects.equals(type, PERMANENT.type)) {
            return null;
        }
        if (!Objects.equals(type, CUSTOM.type)) {
            throw new ClientException("请选择有效期类型");
        }
        if (validDate == null || !validDate.after(new Date())) {
            throw new ClientException("请选择未来的失效时间");
        }
        return validDate;
    }
}
