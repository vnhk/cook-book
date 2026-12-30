package com.bervan.cookbook;

import com.bervan.common.config.EntityConfigValidator;
import com.bervan.common.mapper.BervanDTOMapper;
import com.bervan.cookbook.api.WorkoutSessionDto;
import com.bervan.cookbook.api.WorkoutSessionRestController;
import com.bervan.cookbook.model.WorkoutSession;
import com.bervan.cookbook.service.FitnessAccess;
import com.bervan.cookbook.service.WorkoutSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FitnessControllerTest {
    @Test
    void inheritedRoutesBindConcreteDtoAndRequireVersionForMutations() throws Exception {
        var access = mock(FitnessAccess.class);
        var service = mock(WorkoutSessionService.class);
        var controller = new WorkoutSessionRestController(service, mock(BervanDTOMapper.class),
                mock(EntityConfigValidator.class), access);
        var mvc = MockMvcBuilders.standaloneSetup(controller).build();
        var id = UUID.randomUUID();
        var url = "/api/cook-book/workouts";
        when(access.isCreateRetry(eq(WorkoutSession.class), any())).thenReturn(true);

        mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":\"" + id + "\",\"name\":\"Morning\"}")).andExpect(status().isNotFound());
        verify(access).isCreateRetry(eq(WorkoutSession.class),
                argThat(body -> body instanceof WorkoutSessionDto dto && "Morning".equals(dto.getName())));
        verify(service).loadById(id);
        mvc.perform(put(url + "/" + id).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(delete(url + "/" + id)).andExpect(status().isBadRequest());
        verifyNoMoreInteractions(access);
        mvc.perform(get(url + "/versions")).andExpect(status().isOk());
        verify(service).versions();
    }
}
