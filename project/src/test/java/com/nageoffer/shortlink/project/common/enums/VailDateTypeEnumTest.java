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
import org.junit.jupiter.api.Test;

import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

class VailDateTypeEnumTest {
    @Test
    void permanentClearsStaleDate() {
        assertNull(VailDateTypeEnum.normalize(0, new Date(0)));
        assertNull(VailDateTypeEnum.normalize(0, null));
    }

    @Test
    void customRequiresFutureDate() {
        assertThrows(ClientException.class, () -> VailDateTypeEnum.normalize(1, null));
        assertThrows(ClientException.class, () -> VailDateTypeEnum.normalize(1, new Date(0)));
        assertThrows(ClientException.class, () -> VailDateTypeEnum.normalize(1, new Date()));
        Date future = new Date(System.currentTimeMillis() + 60000);
        assertEquals(future, VailDateTypeEnum.normalize(1, future));
    }

    @Test
    void rejectsUnknownType() {
        assertThrows(ClientException.class, () -> VailDateTypeEnum.normalize(null, null));
        assertThrows(ClientException.class, () -> VailDateTypeEnum.normalize(2, null));
    }
}
